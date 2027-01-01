<p align="center">
  <img src="docs/images/icon.png" alt="Termux-Expressive icon" width="160">
</p>

<h1 align="center">Termux-Expressive</h1>

<p align="center">
  Termux with a Material 3 Expressive interface, a file manager, a package manager and syntax highlighting.
</p>

<p align="center">
  <em>Welcome to Termux-Expressive. A real Linux system right on your phone.</em>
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

Termux-Expressive is an unofficial build of [Termux](https://github.com/termux/termux-app) with a redesigned interface and a set of tools that normally take typing commands: browsing files, managing packages, watching background processes and making backups.

It keeps the package name and data directory of regular Termux (`com.termux`), so your packages, plugins and files work the way they always did. The app version is 0.119.0-beta.3.

This project is a fork of [japNslow/termux-app-material-3](https://github.com/japNslow/termux-app-material-3), which is itself a fork of [termux/termux-app](https://github.com/termux/termux-app). It is not affiliated with the Termux team.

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

### Terminal

- Syntax highlighting at the shell prompt for commands, options, strings, variables and paths.
- Highlighting of errors, warnings, success messages and diffs in command output.
- Select text in the line you are typing, then delete it with Backspace or type over it.
- Extra keys row that follows the terminal colors and fits both portrait and landscape.
- Pinch to change the font size.

### Sessions

- Pin, rename and close sessions from the drawer.
- Export a session to a text file.
- Long press the new session button to create a named or failsafe session.

### Files

- File tree for the Termux directories and shared storage, with search.
- Create, rename, move, copy and delete files.
- Edit files in nano or vim, or open them in another app.
- Jump to a folder in the terminal with `cd`.
- Run scripts and source files in one tap. Python, shell, JavaScript, TypeScript, C, C++, Rust, Go, Java, Kotlin, Ruby, PHP, Lua and other languages are supported, and the needed package is installed if it is missing.
- Open an HTML file through a local server in your browser.

### Packages

- List of installed packages with search.
- Update one package or all of them, with a progress bar.
- Remove a package after seeing everything that will be removed with it.

### Background processes

- See what is still running and search by name or PID.
- View the full command line and copy it.
- Stop one process or all of them.

### Appearance

- Material 3 Expressive interface, with colors taken from your wallpaper on Android 12 and newer.
- Terminal color schemes: Material You, Classic, Catppuccin Mocha, Dracula and Nord.
- Built-in JetBrains Mono font or the system monospace font.
- Two-line prompt whose arrow turns red when a command fails.
- Short welcome message with the most useful commands.
- New app icon.

### Setup and settings

- First run wizard for colors, font, shell and storage access.
- Search across all settings.
- English and Russian interface.
- Repository mirror picker with search.
- Backup and restore of the `home` and `usr` directories.

## Installation

Download an APK from the [latest release](https://github.com/Michalych647/termux-expressive/releases/latest).

| File | Use it for |
| --- | --- |
| `arm64-v8a` | most modern phones |
| `armeabi-v7a` | older 32-bit devices |
| `universal` | any device, but a bigger download |

Android 7 or newer is required. If you are not sure about your architecture, take the `universal` build.

The APKs are signed with the public test key that the official Termux GitHub builds use. Because of that, they install over Termux from GitHub and keep your data. Termux from F-Droid or Google Play is signed with different keys: make a backup first, then uninstall it together with its plugins. The test key is public, so download builds only from this repository.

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
