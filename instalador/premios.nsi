; Instalador de Windows — Premios Alexitos 2026
; Se compila con: makensis -DJRE=<carpeta jre> -DSALIDA=<carpeta jars> premios.nsi
Unicode true
SetCompressor zlib      ; compresión normal, archivo por archivo
!include "MUI2.nsh"

!define NOMBRE "Premios Alexitos 2026"
!define CARPETA "PremiosAlexitos2026"
!define VERSION "1.3.1"
!define DESINST "Software\Microsoft\Windows\CurrentVersion\Uninstall\${CARPETA}"

Name "${NOMBRE}"
OutFile "PremiosAlexitos2026-Instalador.exe"
InstallDir "$LOCALAPPDATA\Programs\${CARPETA}"
RequestExecutionLevel user
BrandingText "Premios Alexitos 2026"
VIProductVersion "${VERSION}.0"
VIAddVersionKey "ProductName" "${NOMBRE}"
VIAddVersionKey "FileDescription" "Instalador del launcher de los Premios Alexitos 2026"
VIAddVersionKey "FileVersion" "${VERSION}"
VIAddVersionKey "LegalCopyright" "alexis27yt"
VIAddVersionKey "CompanyName" "alexis27yt"
VIAddVersionKey "ProductVersion" "${VERSION}"
VIAddVersionKey "OriginalFilename" "PremiosAlexitos2026-Instalador.exe"

!define MUI_ICON "premios.ico"
!define MUI_UNICON "premios.ico"
!define MUI_WELCOMEFINISHPAGE_BITMAP "lateral.bmp"
!define MUI_UNWELCOMEFINISHPAGE_BITMAP "lateral.bmp"
!define MUI_HEADERIMAGE
!define MUI_HEADERIMAGE_RIGHT
!define MUI_HEADERIMAGE_BITMAP "cabecera.bmp"
!define MUI_ABORTWARNING
!define MUI_WELCOMEPAGE_TITLE "¡Bienvenido a los Premios Alexitos 2026!"
!define MUI_WELCOMEPAGE_TEXT "Esto instala el launcher oficial de la gala.$\r$\n$\r$\nNo necesitas tener Minecraft ni Java: el launcher baja todo solo la primera vez que le das JUGAR.$\r$\n$\r$\nDale Instalar para continuar."
!define MUI_FINISHPAGE_RUN
!define MUI_FINISHPAGE_TITLE "¡Listo!"
!define MUI_FINISHPAGE_TEXT "El launcher de los Premios Alexitos 2026 quedó instalado. Tienes un acceso directo en el escritorio."
!define MUI_FINISHPAGE_RUN_TEXT "Abrir el launcher ahora"
!define MUI_FINISHPAGE_RUN_FUNCTION Abrir

!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "Spanish"

Function Abrir
  Exec '"$INSTDIR\runtime\bin\javaw.exe" -jar "$INSTDIR\app\arranque.jar"'
FunctionEnd

AutoCloseWindow true
Function .onInstSuccess
  IfSilent +2
    Call Abrir
FunctionEnd

Section "Launcher"
  SetOutPath "$INSTDIR\runtime"
  File /r "${JRE}\*.*"
  SetOutPath "$INSTDIR\app"
  File "${SALIDA}\arranque.jar"
  File "${SALIDA}\launcher.jar"
  Delete "$INSTDIR\app\launcher-nuevo.jar"
  SetOutPath "$INSTDIR"
  File "premios.ico"
  WriteUninstaller "$INSTDIR\Desinstalar.exe"

  SetOutPath "$INSTDIR\app"
  CreateShortcut "$DESKTOP\${NOMBRE}.lnk" "$INSTDIR\runtime\bin\javaw.exe" '-jar "$INSTDIR\app\arranque.jar"' "$INSTDIR\premios.ico" 0
  CreateDirectory "$SMPROGRAMS\${NOMBRE}"
  CreateShortcut "$SMPROGRAMS\${NOMBRE}\${NOMBRE}.lnk" "$INSTDIR\runtime\bin\javaw.exe" '-jar "$INSTDIR\app\arranque.jar"' "$INSTDIR\premios.ico" 0
  CreateShortcut "$SMPROGRAMS\${NOMBRE}\Desinstalar.lnk" "$INSTDIR\Desinstalar.exe"

  WriteRegStr HKCU "${DESINST}" "DisplayName" "${NOMBRE}"
  WriteRegStr HKCU "${DESINST}" "DisplayVersion" "${VERSION}"
  WriteRegStr HKCU "${DESINST}" "Publisher" "alexis27yt"
  WriteRegStr HKCU "${DESINST}" "DisplayIcon" "$INSTDIR\premios.ico"
  WriteRegStr HKCU "${DESINST}" "UninstallString" '"$INSTDIR\Desinstalar.exe"'
  WriteRegDWORD HKCU "${DESINST}" "NoModify" 1
  WriteRegDWORD HKCU "${DESINST}" "NoRepair" 1
SectionEnd

Section "Uninstall"
  Delete "$DESKTOP\${NOMBRE}.lnk"
  RMDir /r "$SMPROGRAMS\${NOMBRE}"
  RMDir /r "$INSTDIR"
  DeleteRegKey HKCU "${DESINST}"
  MessageBox MB_YESNO|MB_ICONQUESTION "¿Borrar también Minecraft y los archivos de la gala que se descargaron (varios cientos de MB)?" IDNO fin
    RMDir /r "$APPDATA\.premiosalexitos"
  fin:
SectionEnd
