class CWidgetAquaTV extends CWidget {
    setContents(response) {
        const {screens, csrf, message} = response.aquatv;
        this.aqCsrf = csrf;
        const signature = JSON.stringify([screens,message]);
        // Dashboard refresh must not overwrite edits or repeat commands.
        if (this.aqRoot?.isConnected && this.aqSignature === signature) return;
        this.aqSignature = signature;
        super.setContents(response);
        const root = this.aqRoot = this._body.querySelector('.aq-tv');
        if (message) {
            root.textContent = message;
            return;
        }
        root.innerHTML = `
          <aside>
            <div class="aq-line"><strong>Экраны</strong><small class="aq-count"></small></div>
            <input type="search" aria-label="Поиск по названию или IP" placeholder="Название или IP">
            <div class="aq-list"></div>
            <button type="button" class="aq-probe">Проверить связь</button>
            <small class="aq-health" role="status">Проверка доступности веб-страниц</small>
          </aside>
          <section>
            <div class="aq-line"><strong class="aq-head">Выберите экран</strong><button type="button" data-op="state" hidden>Перечитать</button></div>
            <div class="aq-summary"></div>
            <div class="aq-alert" role="status">Выберите устройство в списке, чтобы получить его настройки.</div>
            <form hidden autocomplete="off">
              <div class="aq-grid">
                <label>Имя на приставке<input name="name" maxlength="80" required></label>
                <label>При старте и после сна<select name="mode"><option value="vlc">VLC · поток</option><option value="browser">Браузер · страница</option></select></label>
              </div>
              <div class="aq-url"><label>Адрес потока<input name="url" type="password" maxlength="4096" autocomplete="off" placeholder="udp://@… или rtsp://…"></label>
                <button type="button" class="aq-reveal">Показать</button><button type="button" data-op="testVlc">Тест VLC</button></div>
              <div class="aq-url"><label>Страница браузера<input name="pageUrl" maxlength="4096" placeholder="https://…"></label>
                <button type="button" data-op="testBrowser">Тест браузера</button></div>
              <div class="aq-flags">
                <label><input type="checkbox" name="enabled">Автозапуск</label>
                <label><input type="checkbox" name="boot">При включении</label>
                <label><input type="checkbox" name="wake">После сна</label>
                <label><input type="checkbox" name="retryNetwork">При возврате сети</label>
              </div>
              <div class="aq-grid">
                <label>Загрузка, с<input type="number" min="0" max="120" name="bootDelay" required></label>
                <label>Пробуждение, с<input type="number" min="0" max="120" name="wakeDelay" required></label>
              </div>
              <div class="aq-buttons">
                <button type="button" class="aq-primary" data-op="save">Сохранить</button>
                <button type="button" data-op="apply">Сохранить и запустить</button>
                <button type="button" data-op="play">Запустить сохранённое</button>
                <button type="button" data-op="cancel">Отменить отсчёт</button>
              </div>
              <small>Тест открывает указанный адрес на ТВ без сохранения. Отправка команды не подтверждает воспроизведение.</small>
              <details><summary>Журнал устройства</summary><pre></pre></details>
            </form>
          </section>`;
        const q = s => root.querySelector(s);
        const form = q('form'), rows = new Map(), alert = q('.aq-alert');
        const fields = [...form.querySelectorAll('[name]')];
        let current = null, revision = null, busy = false, dirty = false;
        const stamp = () => new Date().toLocaleTimeString('ru-RU');
        const notice = (text, bad=false) => {
            alert.textContent = text;
            alert.classList.toggle('aq-error',bad);
        };
        const mark = (id, text, ok) => {
            const status=rows.get(id).querySelector('small');
            status.textContent=text+' · '+stamp();
            status.className=ok?'aq-up':'aq-down';
        };
        const call = async (id, op, data={}) => {
            const answer = await fetch('zabbix.php?action=widget.aquatv.command', {
                method:'POST', headers:{'Content-Type':'application/json'}, cache:'no-store',
                body:JSON.stringify({...this.aqCsrf,screen:id,op,data})
            });
            let body;
            try { body = await answer.json(); }
            catch { throw Error('Проверьте сеанс Zabbix и права доступа.'); }
            if (!answer.ok || !body.ok) throw Error(body.failure || 'Запрос отклонён. Обновите дашборд.');
            return body.device;
        };
        const run = async (device, op) => {
            if (busy || !device) return;
            if (op==='state' && dirty && !confirm('Сбросить несохранённые изменения?')) return;
            const data = {};
            if (op!=='state') {
                if (revision===null || device!==current) return;
                data.base=revision;
                if (op==='save' || op==='apply') {
                    if (!form.reportValidity()) return;
                    data.cfg=Object.fromEntries(fields.map(f=>[f.name, f.type==='checkbox'?f.checked:
                        f.type==='number'?Number(f.value):f.value.trim()]));
                }
                if (op==='testVlc' || op==='testBrowser') {
                    data.testUrl=form.elements.namedItem(op==='testVlc'?'url':'pageUrl').value.trim();
                }
            }
            if (op==='state') {
                current=device;
                revision=null; dirty=false;
                form.hidden=true;
                q('.aq-summary').textContent='';
                q('.aq-head').textContent=device.label+' · '+device.addr;
                q('[data-op=state]').hidden=false;
                for (const [id,btn] of rows) btn.setAttribute('aria-pressed',String(id===device.id));
            }
            busy=true;
            const controls=root.querySelectorAll('button:not(.aq-probe),form input,form select');
            controls.forEach(f=>f.disabled=true);
            notice('Запрос к '+device.addr+'…');
            try {
                const state=await call(device.id,op,data);
                if (op==='state'||op==='save'||op==='apply') {
                    for (const f of fields) {
                        if (f.type==='checkbox') f.checked=!!state.cfg[f.name];
                        else f.value=state.cfg[f.name] ?? (f.name==='mode'?'vlc':'');
                    }
                    revision=state.revision;
                    dirty=false;
                    form.elements.namedItem('url').type='password';
                    q('.aq-reveal').textContent='Показать';
                    form.hidden=false;
                }
                mark(device.id, 'Ответ ТВ', true);
                q('.aq-summary').textContent=[state.model,state.home?'HOME AquaTV':'Другой HOME',
                    state.vlc?'VLC установлен':'Нет VLC',state.state,'Версия настроек '+state.revision].join('   ·   ');
                q('pre').textContent=(state.log||'').trim().split('\n').reverse().join('\n');
                notice((op==='state'?'Настройки получены':state.result||'Ответ получен')+' · '+stamp()+(dirty?' · Есть несохранённые изменения':''));
            }
            catch (e) {
                notice(e.message,true);
                mark(device.id,'Ошибка запроса',false);
            }
            finally {
                busy=false;
                controls.forEach(f=>f.disabled=false);
            }
        };
        q('.aq-count').textContent=screens.length;
        for (const device of screens) {
            const b=document.createElement('button');
            b.type='button';
            b.setAttribute('aria-pressed','false');
            for (const [tag,text] of [['strong',device.label],['span',device.addr],['small','Не проверено']]) {
                const el=document.createElement(tag);el.textContent=text;b.append(el);
            }
            b.onclick=()=>run(device,'state');
            rows.set(device.id,b);q('.aq-list').append(b);
        }
        const filter=q('[type=search]');
        filter.oninput=()=>{
            let n=0;
            for (const d of screens) {
                const show=(d.label+' '+d.addr).toLowerCase().includes(filter.value.toLowerCase().trim());
                rows.get(d.id).hidden=!show;
                if (show) n++;
            }
            q('.aq-count').textContent=n+' / '+screens.length;
        };
        q('.aq-probe').onclick=async () => {
            const button=q('.aq-probe');
            button.disabled=true;
            const list=screens.filter(s=>!rows.get(s.id).hidden);
            let up=0,n=0;
            q('.aq-health').textContent='Проверка…';
            for (const d of list) {
                if (!root.isConnected) break;
                try {await call(d.id,'probe');mark(d.id,'Веб доступен',true);up++;}
                catch {mark(d.id,'Нет ответа',false);}
                q('.aq-health').textContent='Веб доступен · '+up+' из '+(++n);
            }
            if (!list.length) q('.aq-health').textContent='Нет экранов по фильтру';
            button.disabled=false;
        };
        q('.aq-reveal').onclick=()=>{
            const f=form.elements.namedItem('url');
            f.type=f.type==='password'?'text':'password';
            q('.aq-reveal').textContent=f.type==='text'?'Скрыть':'Показать';
        };
        form.oninput=()=>{dirty=true;notice('Есть несохранённые изменения');};
        form.onsubmit=e=>e.preventDefault();
        root.querySelectorAll('[data-op]').forEach(b=>b.onclick=()=>run(current,b.dataset.op));
    }
}
