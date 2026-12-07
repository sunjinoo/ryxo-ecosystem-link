DESKTOP STUDIO X - INFINITY EDITION
Version 2.0.0.1 (build infinity.1) - Windows x64
Copyright (c) 2026 Mohamed.A.F. All Rights Reserved.

START IT
  Double-click "DESKTOP STUDIO X.cmd" in this folder.
  Nothing needs installing and nothing is written outside your user profile.
  The first start may take a few seconds: the app reads real counters from this PC.

WHAT IS IN THIS FOLDER
  DESKTOP STUDIO X.cmd   the launcher you double-click
  runtime\               the runtime this app carries with it, so no separate install is needed
  lib\                   the application and the components it uses
  bin\desktop-studio-x.bat  the same launcher with a console window, for when you want to read the log
  THIRD-PARTY-NOTICES.txt   every bundled component, its version and its full licence text

WHERE YOUR SETTINGS LIVE
  %APPDATA%\DesktopStudioX\   (usually C:\Users\<you>\AppData\Roaming\DesktopStudioX)
  settings, logs and your own skins and themes stay there. Deleting that folder resets the app.
  To keep everything inside this folder instead, create a folder named "data" next to the launcher:
  the app then uses it and writes nothing outside this folder.

WINDOWS FEATURES
  The notification area icon, starting with Windows, taskbar and desktop integration, wallpaper
  handling and game detection are all part of this build. If a window ever closes when you expected
  it to stay in the notification area, or a desktop change does not take effect, run
  bin\desktop-studio-x.bat: the console shows what happened and the log keeps the details.
