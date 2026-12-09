Ryxo - INFINITY EDITION
Version 2.0.0 (build infinity.1) - Windows x64
Copyright (c) 2026 Mohamed.A.F. All Rights Reserved.

START IT
  Double-click "Ryxo.cmd" in this folder.
  Nothing needs installing and nothing is written outside your user profile.
  The first start may take a few seconds: the app reads real counters from this PC.
  If it cannot start, a message box says why, with the end of the app's own log:
  %APPDATA%\Ryxo\logs\ryxo.log (or data\logs\ryxo.log when the portable "data"
  folder below is in use). The launcher writes the exact command it ran to
  launcher.log in the same folder, so a start that fails before the app can log
  anything still leaves a record.

WHAT IS IN THIS FOLDER
  Ryxo.cmd   the launcher you double-click
  runtime\               the runtime this app carries with it, so no separate install is needed
  lib\                   the application and the components it uses
  bin\ryxo.bat  the same launcher with a console window, for when you want to read the log
  THIRD-PARTY-NOTICES.txt   every bundled component, its version and its full licence text

WHERE YOUR SETTINGS LIVE
  %APPDATA%\Ryxo\   (usually C:\Users\<you>\AppData\Roaming\Ryxo)
  settings, logs and your own skins and themes stay there. Deleting that folder resets the app.
  To keep everything inside this folder instead, create a folder named "data" next to the launcher:
  the app then uses it and writes nothing outside this folder.

WINDOWS FEATURES
  The notification area icon, starting with Windows, taskbar and desktop integration, wallpaper
  handling and game detection are all part of this build. If a window ever closes when you expected
  it to stay in the notification area, or a desktop change does not take effect, run
  bin\ryxo.bat: the console shows what happened and the log keeps the details.
