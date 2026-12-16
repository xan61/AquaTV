# AquaTV

Co-authors [xan61](https://github.com/xan61) and ChatGPT · [MIT](LICENSE)

**Start a video stream or a web dashboard when an Android TV box boots or wakes up.**

**100% vibe-coded.** I described how the screens should work, tested AquaTV on real hardware and reported what went wrong. ChatGPT wrote every line of the project code. I didn’t write a single line myself. — xan61

[По-русски](README.ru.md) · [Device setup](docs/SETUP.md) · [Zabbix widget](integrations/zabbix/README.md) · [Security](SECURITY.md)

AquaTV is a small Java controller for unattended displays. Pick a stream for VLC or a page for the default browser. A configurable delay gives the network time to come up. A remote operator can switch the display from a phone without reaching for a keyboard.

| Use case | Components |
| --- | --- |
| One screen with a remote control | Android app and VLC or a browser |
| One screen managed over a trusted LAN | Enable the built-in HTTP page on the device |
| Multiple screens in Zabbix 7.4.7 | Install the optional [native widget](integrations/zabbix/README.md) |
| Separate HTTPS control panel | Use the optional [PHP and SQLite service](integrations/panel/README.md) |

The two server integrations are independent. Local startup works without either of them. The current controls are in Russian.

## Try it on one screen

1. Use Android 9 or later (API 28+). First open your stream directly in VLC for Android, or set a default web browser.
2. Build the app from this checkout with JDK 17, Android SDK Platform 34 and Build Tools 34.0.0. Set `ANDROID_HOME` to your SDK directory or open the project root in Android Studio.
3. Run the following in a terminal at the project root. On Windows use `.\gradlew.bat :app:assembleDebug` in PowerShell.

```sh
sh ./gradlew :app:assembleDebug
```

Install `app/build/outputs/apk/debug/app-debug.apk` on a test device. Enter your own URL, enable the controller and select the boot and wake events. Use the [button-by-button guide](docs/SETUP.md) to try HOME mode and to restore the previous launcher.

> Direct web control is off by default. It uses unencrypted HTTP, including the PIN and stream URLs. Use an isolated management network and keep port 8088 off the internet.

## What has been tested

The original 0.2.7 build was exercised on an X96 Q with UDP playback, browser switching, settings persistence and wake-up. This source edition has a separate Android ID (`dev.aquatv.launcher`) and sample channel presets. Its launcher label is AquaTV Community. It installs independently. Test it on your own firmware before rollout.

The parser accepts UDP, RTP, RTSP(S) and HTTP(S) stream URLs. VLC handles decoding, including playlist support. A launch request does not verify video playback. Some firmware limits background launches, hides the HOME chooser or suspends the device when the display powers off.

## Development

[Mobile and desktop workflow (RU)](docs/WORKFLOW.md) · [Status](docs/STATUS.md) · [Architecture](PROJECT_CONTEXT.md) · [Roadmap](ROADMAP.md) · [Test builds](https://github.com/xan61/AquaTV/actions/workflows/check.yml)

Run `sh tests/run.sh` or `.\tests\run.ps1` with JDK 17. Tests use loopback and require no Android device. See [test plan](docs/TESTING.md), [contribution guide](CONTRIBUTING.md) and [change notes](CHANGELOG.md).

## License

The original AquaTV code and documentation, including the Android app, PHP panel and Zabbix widget, are available under the [MIT License](LICENSE). You can use, modify, sell and distribute them, including in commercial products. Include the copyright and permission notices in all copies or substantial portions of the software.

AquaTV is provided **“AS IS”**, without warranty. Test it on your hardware before deployment.

The bundled Gradle Wrapper has its own [license](gradle/wrapper/LICENSE) and [notices](gradle/wrapper/NOTICE). VLC, Android and Zabbix are separate projects. No player, video streams or Zabbix installation are bundled.
