; The installer, from what windows.ps1 put in target\dist\FHTube. For the user only, no admin.
[Setup]
; Never changes: it is how an update finds the version before it.
AppId={{9E325D6B-10FE-53CE-9002-E8DD24BFC21D}
AppName=FHTube
AppVersion={#Version}
AppVerName=FHTube {#Version}
AppPublisher=FHTube
DefaultDirName={autopf}\FHTube
PrivilegesRequired=lowest
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
DisableProgramGroupPage=yes
DisableDirPage=auto
LicenseFile=..\LICENSE
SetupIconFile=..\assets\icon.ico
UninstallDisplayIcon={app}\fhtube.exe
UninstallDisplayName=FHTube
WizardStyle=modern
Compression=lzma2/max
SolidCompression=yes
OutputDir=..\target\dist
OutputBaseFilename=FHTube-{#Version}-windows-x64-setup

[Languages]
Name: "pl"; MessagesFile: "compiler:Languages\Polish.isl"
Name: "en"; MessagesFile: "compiler:Default.isl"

[Files]
Source: "..\target\dist\FHTube\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs

[Tasks]
Name: desktopicon; Description: "{cm:CreateDesktopIcon}"; Flags: unchecked

[Icons]
Name: "{autoprograms}\FHTube"; Filename: "{app}\fhtube.exe"
Name: "{autodesktop}\FHTube"; Filename: "{app}\fhtube.exe"; Tasks: desktopicon

[Run]
Filename: "{app}\fhtube.exe"; Description: "{cm:LaunchProgram,FHTube}"; Flags: nowait postinstall skipifsilent
; The app updating itself: it is opened again.
Filename: "{app}\fhtube.exe"; Flags: nowait skipifnotsilent

[Code]
const WebView2 = 'Microsoft\EdgeUpdate\Clients\{F3017226-FE2A-4295-8BDF-00C3A9A7E4C5}';

function HasWebView2: Boolean;
var V: String;
begin
  Result := (RegQueryStringValue(HKLM32, 'SOFTWARE\' + WebView2, 'pv', V) or RegQueryStringValue(HKCU, 'Software\' + WebView2, 'pv', V)) and (V <> '') and (V <> '0.0.0.0');
end;

{ Only signing in needs it, and Windows 11 has it, so a word is enough. }
procedure CurStepChanged(Step: TSetupStep);
begin
  if (Step = ssPostInstall) and not HasWebView2 then
    SuppressibleMsgBox('FHTube jest zainstalowany. Do logowania potrzebny jest jeszcze WebView2 od Microsoftu, którego ten komputer nie ma:' + #13#10 + 'https://developer.microsoft.com/microsoft-edge/webview2/', mbInformation, MB_OK, IDOK);
end;
