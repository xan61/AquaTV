package dev.aquatv.launcher;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.net.Uri;
import java.net.URI;
import java.util.Locale;

final class StartTarget {
    static String mode(Context c){return Config.get(c).getString("mode","vlc");}
    static String page(Context c){return Config.get(c).getString("pageUrl","");}
    static boolean browser(Context c){return "browser".equals(mode(c));}
    static String url(Context c){return browser(c)?page(c):Config.url(c);}
    static boolean pageValid(String text){
        try{
            URI u=new URI(text);
            String scheme=u.getScheme()==null?"":u.getScheme().toLowerCase(Locale.ROOT);
            return text.length()<=4096 && (scheme.equals("https")||scheme.equals("http"))
                && u.getHost()!=null && !u.getHost().isEmpty() && u.getPort()!=0 && u.getPort()<=65535;
        }catch(Exception e){return false;}
    }
    static boolean valid(String mode,String stream,String page){
        if(!"browser".equals(mode)&&!"vlc".equals(mode))return false;
        if(!stream.isEmpty()&&!StreamUrl.valid(stream))return false;
        if(!page.isEmpty()&&!pageValid(page))return false;
        return "browser".equals(mode)?!page.isEmpty():!stream.isEmpty();
    }
    static String open(Context c,String target,String address,String reason){
        if("vlc".equals(target)){
            if(!StreamUrl.valid(address))return "Проверьте URL потока";
            return VlcLauncher.launch(c,address,reason,true)?"Запрос VLC отправлен":"Ошибка запуска VLC";
        }
        if(!"browser".equals(target)||!pageValid(address))return "Нужен HTTP(S) URL страницы";
        Intent open=new Intent(Intent.ACTION_VIEW,Uri.parse(address).normalizeScheme())
            .addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        // Resolve a generic website first, so an installed deep-link handler cannot take over.
        Intent generic=new Intent(Intent.ACTION_VIEW,Uri.parse("https://example.invalid/")).addCategory(Intent.CATEGORY_BROWSABLE);
        ResolveInfo chosen=c.getPackageManager().resolveActivity(generic,PackageManager.MATCH_DEFAULT_ONLY);
        if(chosen==null){Journal.add(c,"BROWSER_MISSING");return "Не найден браузер";}
        if("android".equals(chosen.activityInfo.packageName)){
            Journal.add(c,"BROWSER_DEFAULT_REQUIRED");return "Выберите браузер по умолчанию в Android";
        }
        open.setPackage(chosen.activityInfo.packageName);
        try{
            c.startActivity(open);
            Journal.add(c,"BROWSER_LAUNCH_REQUEST "+reason);
            return "Запрос браузеру отправлен";
        }catch(RuntimeException e){
            Journal.add(c,"BROWSER_LAUNCH_ERROR "+e.getClass().getSimpleName());
            return "Ошибка запуска браузера";
        }
    }
    static boolean launch(Context c,String reason){
        String result=open(c,mode(c),url(c),reason);
        return result.startsWith("Запрос");
    }
}
