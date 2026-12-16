; Se compila con empaquetar.ps1, que indica Version, Programa y Salida.
#define Nombre "Mi Gimnasio"
#define Datos "{commonappdata}\GestionGym"

[Setup]
; No cambiar AppId: así Windows reconoce las versiones nuevas como la misma aplicación.
AppId={{6B0B1D0E-6C0B-4C43-9D0E-3F8C2A5E7B14}
AppName={#Nombre}
AppVersion={#Version}
AppVerName={#Nombre}
AppPublisher={#Nombre}
VersionInfoVersion={#Version}
DefaultDirName={autopf}\{#Nombre}
DisableProgramGroupPage=yes
DisableDirPage=yes
PrivilegesRequired=admin
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
MinVersion=10.0
CloseApplications=yes
RestartApplications=no
; Al terminar le avisa a Windows que vuelva a leer los iconos.
ChangesAssociations=yes
SetupIconFile=app.ico
UninstallDisplayIcon={app}\{#Nombre}.exe
WizardStyle=modern
Compression=lzma2/max
SolidCompression=yes
OutputDir={#Salida}
OutputBaseFilename=Instalar Mi Gimnasio {#Version}

[Languages]
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"

[Messages]
es.ConfirmUninstall=¿Quitar %1 de este equipo?%n%nLos datos del gimnasio y sus respaldos se conservan. Si lo instalas de nuevo, volverán a aparecer.

[Dirs]
; Cualquier cuenta de Windows de este equipo debe poder trabajar con la misma base.
Name: "{#Datos}"; Permissions: users-modify; Flags: uninsneveruninstall
Name: "{#Datos}\datos"; Flags: uninsneveruninstall

[InstallDelete]
; Una versión nueva no debe mezclarse con archivos de la anterior.
Type: filesandordirs; Name: "{app}\app"
Type: filesandordirs; Name: "{app}\runtime"

[Files]
Source: "{#Programa}\*"; DestDir: "{app}"; Flags: ignoreversion recursesubdirs createallsubdirs
; El programa lo reemplaza con el logo del gimnasio.
Source: "app.ico"; DestDir: "{#Datos}\datos"; DestName: "icono.ico"; Flags: onlyifdoesntexist uninsneveruninstall

[Icons]
Name: "{autodesktop}\{#Nombre}"; Filename: "{app}\{#Nombre}.exe"; IconFilename: "{#Datos}\datos\icono.ico"
Name: "{autoprograms}\{#Nombre}"; Filename: "{app}\{#Nombre}.exe"; IconFilename: "{#Datos}\datos\icono.ico"

[Run]
Filename: "{app}\{#Nombre}.exe"; Description: "Abrir {#Nombre}"; Flags: nowait postinstall skipifsilent
