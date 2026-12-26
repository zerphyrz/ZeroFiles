# ZeroFiles

A fast, dark, no-nonsense file manager for Android 6.0+. ZeroFiles is a fork of [Material Files](https://github.com/zhanghai/MaterialFiles) by Hai Zhang, with a new interface, more tools and no trackers.

## Features

- **Compact dark interface** with rounded icon tiles, item counts, a pure black theme, and adjustable primary and accent colors.
- **Collections**: recent files, photos, music, videos and documents from the whole device.
- **Trash bin** for files on device, with restore and optional automatic deletion.
- **Storage analyzer** that shows what takes up space, folder by folder.
- **Applications**: open, back up or uninstall installed apps.
- **Hidden folders**: keep files and folders out of the list without renaming them. This only affects ZeroFiles and is not a security feature.
- **Archives**: view, extract and create common compressed files.
- **Network storage**: FTP, SFTP, SMB and WebDAV, plus a built-in FTP server.
- **Root support**, symbolic links, file permissions and SELinux contexts.

## Privacy

ZeroFiles contains no analytics, crash reporting, ads or Google Play Services. It only uses the network for the servers you add and the FTP server you start.

## Building

```
./gradlew assembleDebug
```

To build a signed release, copy `signing.properties.example` to `signing.properties`, fill it in, and run `./gradlew assembleRelease`. Never commit your keystore.

## License

ZeroFiles is based on Material Files, Copyright (C) 2018 Hai Zhang, and is licensed under the same terms:

    This program is free software: you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation, either version 3 of the License, or
    (at your option) any later version.

    This program is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <https://www.gnu.org/licenses/>.

See [LICENSE](LICENSE) for the full text.
