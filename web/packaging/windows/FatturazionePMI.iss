; Inno Setup 6 — installer moderno Fatturazione PMI
; Requisiti build: Windows + Inno Setup + payload jpackage (app-image) in .\payload\FatturazionePMI\

#define MyAppName "Fatturazione PMI"
#define MyAppExeName "FatturazionePMI.exe"
#define MyAppVersion "1.0.0"
#define MyAppPublisher "Nexsite"
#define MyAppURL "https://nexsite.it"

[Setup]
AppId={{A7C3E2F1-9B48-4D2E-8F1A-5C6D7E8F9A0B}
AppName={#MyAppName}
AppVersion={#MyAppVersion}
AppPublisher={#MyAppPublisher}
AppPublisherURL={#MyAppURL}
DefaultDirName={autopf}\FatturazionePMI
DefaultGroupName={#MyAppName}
DisableProgramGroupPage=no
AllowNoIcons=yes
OutputDir=..\..\pacchetto windows
OutputBaseFilename=FatturazionePMI-Setup-{#MyAppVersion}
SetupIconFile=..\..\..\src\main\resources\app-icon.ico
Compression=lzma2
SolidCompression=yes
WizardStyle=modern
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
PrivilegesRequired=lowest
PrivilegesRequiredOverridesAllowed=dialog
DirExistsWarning=no
UsePreviousAppDir=yes
UninstallDisplayIcon={app}\{#MyAppExeName}

[Languages]
Name: "italian"; MessagesFile: "compiler:Languages\Italian.isl"
Name: "english"; MessagesFile: "compiler:Default.isl"

[Tasks]
Name: "desktopicon"; Description: "Crea un'icona sul Desktop"; GroupDescription: "Icone aggiuntive:"; Flags: checkedonce

[Files]
; Payload generato da jpackage --type app-image su Windows
Source: "payload\FatturazionePMI\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs

[Icons]
Name: "{group}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"
Name: "{group}\Disinstalla {#MyAppName}"; Filename: "{uninstallexe}"
Name: "{autodesktop}\{#MyAppName}"; Filename: "{app}\{#MyAppExeName}"; Tasks: desktopicon

[Run]
Filename: "{app}\{#MyAppExeName}"; Description: "Avvia {#MyAppName}"; Flags: nowait postinstall skipifsilent
