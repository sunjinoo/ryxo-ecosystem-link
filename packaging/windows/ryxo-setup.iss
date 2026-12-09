; RYXO Desktop - one Setup file per edition, compiled by Inno Setup on Windows.
;
; The tree it packs is the one packaging/build-windows-edition.sh produces (runtime/, lib/, the launchers,
; the icon, the notices). That script compiles this file at the end of each edition build, so one command
; per edition yields one Setup file:
;
;   ISCC /Qp /Dedition=lite /Dverfile=2.0.0.1 /Dsrc=<tree> /Doutdir=<dist> /Dico=<icon> packaging/windows/ryxo-setup.iss
;
; Nothing is downloaded at install time: the whole payload is inside the Setup file.

#ifndef edition
  #define edition "lite"
#endif
#ifndef verfile
  #define verfile "2.0.0.1"
#endif
#ifndef src
  #define src "build\pack-win-lite"
#endif
#ifndef outdir
  #define outdir "dist"
#endif
#ifndef ico
  #define ico "packaging\windows\ryxo.ico"
#endif

#define EditionTitle Copy(UpperCase(Copy(edition, 1, 1)) + Copy(edition, 2, 200), 1, 200)

[Setup]
AppId=Ryxo.Desktop.{#edition}
AppName=Ryxo - {#EditionTitle} Edition
AppVersion={#verfile}
AppVerName=Ryxo - {#EditionTitle} Edition {#verfile}
AppPublisher=Mohamed.A.F
DefaultDirName={localappdata}\Ryxo
DefaultGroupName=Ryxo - {#EditionTitle} Edition
AllowNoIcons=no
OutputDir={#outdir}
OutputBaseFilename=Ryxo-{#verfile}-{#edition}-setup
SetupIconFile={#ico}
UninstallDisplayIcon={app}\ryxo.ico
UninstallDisplayName=Ryxo - {#EditionTitle} Edition
Compression=lzma2/max
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
PrivilegesRequired=lowest
ShowLanguageDialog=no

[Languages]
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "Create a desktop shortcut"; GroupDescription: "Additional shortcuts:"; Flags: checkedonce

[Files]
Source: "{#src}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\Ryxo - {#EditionTitle} Edition"; Filename: "{app}\Ryxo.cmd"; IconFilename: "{app}\ryxo.ico"; WorkingDir: "{app}"
Name: "{group}\Uninstall Ryxo - {#EditionTitle} Edition"; Filename: "{uninstallexe}"
Name: "{autodesktop}\Ryxo - {#EditionTitle} Edition"; Filename: "{app}\Ryxo.cmd"; IconFilename: "{app}\ryxo.ico"; WorkingDir: "{app}"; Tasks: desktopicon

[Run]
Filename: "{app}\Ryxo.cmd"; Description: "Launch Ryxo - {#EditionTitle} Edition"; Flags: nowait postinstall skipifsilent shellexec

[UninstallDelete]
Type: filesandordirs; Name: "{app}"
