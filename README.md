<p align="center">
  <img src="docs/images/icon.png" alt="Termux-Expressive icon" width="160">
</p>

<h1 align="center">Termux-Expressive</h1>

<p align="center">
  Termux with a Material 3 Expressive interface.
</p>

<p align="center">
  <em>Welcome to Termux-Expressive. Linux in your pocket.</em>
</p>

<p align="center">
  <a href="https://github.com/Michalych647/termux-expressive/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/Michalych647/termux-expressive?include_prereleases&style=flat-square"></a>
  <a href="https://github.com/Michalych647/termux-expressive/stargazers"><img alt="Stars" src="https://img.shields.io/github/stars/Michalych647/termux-expressive?style=flat-square"></a>
  <a href="https://github.com/Michalych647/termux-expressive/forks"><img alt="Forks" src="https://img.shields.io/github/forks/Michalych647/termux-expressive?style=flat-square"></a>
  <a href="https://github.com/Michalych647/termux-expressive/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/Michalych647/termux-expressive/total?style=flat-square"></a>
  <a href="https://github.com/Michalych647/termux-expressive/issues"><img alt="Open issues" src="https://img.shields.io/github/issues/Michalych647/termux-expressive?style=flat-square"></a>
  <a href="https://github.com/Michalych647/termux-expressive/commits/main"><img alt="Last commit" src="https://img.shields.io/github/last-commit/Michalych647/termux-expressive?style=flat-square"></a>
  <a href="COPYING"><img alt="License" src="https://img.shields.io/github/license/Michalych647/termux-expressive?style=flat-square"></a>
  <img alt="Android 7+" src="https://img.shields.io/badge/Android-7%2B-3DDC84?style=flat-square&logo=android&logoColor=white">
</p>

## About

Termux-Expressive is an unofficial build of [Termux](https://github.com/termux/termux-app) with a redesigned Material 3 interface. It keeps the package name and data directory of regular Termux (`com.termux`), so your packages, plugins and files work the way they always did. The app version is 0.119.0-beta.3.

This project is a fork of [japNslow/termux-app-material-3](https://github.com/japNslow/termux-app-material-3), which is itself a fork of [termux/termux-app](https://github.com/termux/termux-app). The look and feel started there and this repository continues on its own. It is not affiliated with the Termux team.

## Screenshots

<table align="center">
  <tr>
    <td align="center"><img src="docs/images/terminal.jpg" width="240" alt="Terminal"><br>Terminal</td>
    <td align="center"><img src="docs/images/drawer.jpg" width="240" alt="Session drawer"><br>Sessions and background processes</td>
    <td align="center"><img src="docs/images/settings.jpg" width="240" alt="Settings"><br>Settings</td>
  </tr>
  <tr>
    <td align="center"><img src="docs/images/mirrors.jpg" width="240" alt="Repository mirrors"><br>Repository mirrors</td>
    <td align="center"><img src="docs/images/backup.jpg" width="240" alt="Backup and restore"><br>Backup and restore</td>
    <td></td>
  </tr>
</table>

## Features

- Material 3 interface with colors taken from your wallpaper on Android 12 and newer.
- First run setup wizard for terminal colors, font and shell, instead of the plain installer dialog.
- Terminal color schemes: Material You, Classic, Catppuccin Mocha, Dracula and Nord.
- Built-in JetBrains Mono font with a choice of size.
- Two-line prompt and a short welcome message, both configurable on the terminal appearance screen.
- Redesigned drawer with sessions, a list of background processes you can stop, and an extra keys row in the terminal colors.
- Search across settings and a language setting.
- Repository mirror picker with search.
- Backup and restore of the home and usr directories.
- New app icon and a Russian translation of the new interface.

## Installation

Download an APK from the [latest release](https://github.com/Michalych647/termux-expressive/releases/latest).

| File | Use it for |
| --- | --- |
| `arm64-v8a` | most modern phones |
| `armeabi-v7a` | older 32-bit devices |
| `universal` | any device, but a bigger download |

Android 7 or newer is required. If you are not sure about your architecture, take the `universal` build.

The APKs are signed with the public test key that the official Termux GitHub builds use. Because of that, they install over Termux from GitHub and keep your data. Termux from F-Droid or Google Play is signed with different keys: uninstall it together with its plugins first, and make a backup before you do. The test key is public, so download builds only from this repository.

## Building

You need a JDK and the Android SDK (compileSdk 36).

```
export TERMUX_PACKAGE_VARIANT=apt-android-7
bash gradlew assembleDebug
```

The APK files appear in `app/build/outputs/apk/`.

## Support

Found a bug or have an idea? Open an [issue](https://github.com/Michalych647/termux-expressive/issues). The author is [Michalych647](https://github.com/Michalych647).

## License

The app is released under GPLv3 only, like upstream Termux. The full text is in [`COPYING`](COPYING). Exceptions for individual libraries are listed in [`LICENSE.md`](LICENSE.md) and [`termux-shared/LICENSE.md`](termux-shared/LICENSE.md).

## Credits

Thanks to the [Termux](https://github.com/termux) team for the app and to [japNslow](https://github.com/japNslow) for the fork this project is built on.
