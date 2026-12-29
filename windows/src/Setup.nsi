Target amd64-unicode
Unicode true
!include MUI2.nsh
Name "PDF Solutionz"
OutFile "dist\PDF-Solutionz-Setup-x64.exe"
InstallDir "$LOCALAPPDATA\Programs\PDF Solutionz"
InstallDirRegKey HKCU "Software\PDFSolutionz" "Folder"
RequestExecutionLevel user
ManifestDPIAware true
SetCompressor /SOLID lzma
SetCompressorDictSize 64
CRCCheck force
BrandingText "PDF Solutionz  /  Windows x64"
VIProductVersion 2.0.0.0
VIAddVersionKey "CompanyName" "PDF Solutionz"
VIAddVersionKey "ProductName" "PDF Solutionz"
VIAddVersionKey "FileDescription" "PDF Solutionz offline installer"
VIAddVersionKey "FileVersion" "2.0.0"
VIAddVersionKey "ProductVersion" "2.0.0"
VIAddVersionKey "LegalCopyright" "PDF Solutionz contributors. AGPL-3.0-or-later."
!define MUI_ICON "build\app\solutionz.ico"
!define MUI_UNICON "build\app\solutionz.ico"
!define MUI_ABORTWARNING
!define MUI_HEADERIMAGE
!define MUI_HEADERIMAGE_RIGHT
!define MUI_HEADERIMAGE_BITMAP "checks\header.bmp"
!define MUI_WELCOMEFINISHPAGE_BITMAP "checks\side.bmp"
!define MUI_FINISHPAGE_RUN "$INSTDIR\PDF Solutionz.exe"
!define MUI_FINISHPAGE_RUN_TEXT "Open PDF Solutionz"
!define MUI_FINISHPAGE_TEXT "Open PDF Solutionz from your desktop or the Start menu.$\r$\n$\r$\nTo get started, choose a PDF or drag one onto the window."
!define MUI_DIRECTORYPAGE_TEXT_TOP "Choose an empty folder on a drive where you can save files. Setup installs PDF Solutionz for your Windows account.$\r$\n$\r$\nIncludes PyMuPDF, offline layout analysis and English OCR."
!define MUI_DIRECTORYPAGE_TEXT_DESTINATION "Installation folder"
!define MUI_PAGE_CUSTOMFUNCTION_LEAVE CheckDestination
!insertmacro MUI_PAGE_DIRECTORY
!insertmacro MUI_PAGE_INSTFILES
!insertmacro MUI_PAGE_FINISH
!insertmacro MUI_UNPAGE_CONFIRM
!insertmacro MUI_UNPAGE_INSTFILES
!insertmacro MUI_LANGUAGE "English"
!define KEY "Software\Microsoft\Windows\CurrentVersion\Uninstall\PDFSolutionz"
Function .onInit
 SetRegView 64
 SetShellVarContext current
FunctionEnd
Function CheckDestination
 StrLen $0 $INSTDIR
 IntCmp $0 115 checkdir checkdir toolong
 toolong:
 MessageBox MB_OK|MB_ICONEXCLAMATION "Please use a shorter path (up to 115 characters)." /SD IDOK
 Abort
 checkdir:
 ReadRegStr $1 HKCU "Software\PDFSolutionz" "Folder"
 StrCmp $1 "" checkempty
 IfFileExists "$1\PDF Solutionz.exe" 0 checkempty
 StrCmp $1 $INSTDIR done
 MessageBox MB_OK|MB_ICONEXCLAMATION "To install in a different folder, uninstall your existing copy of PDF Solutionz first." /SD IDOK
 Abort
 checkempty:
 IfFileExists "$INSTDIR\*.*" 0 done
 FindFirst $1 $2 "$INSTDIR\*.*"
 loop:
 StrCmp $2 "" empty
 StrCmp $2 "." more
 StrCmp $2 ".." more
 FindClose $1
 MessageBox MB_OK|MB_ICONEXCLAMATION "Please choose an empty folder or create a new folder for PDF Solutionz." /SD IDOK
 Abort
 more:
 FindNext $1 $2
 Goto loop
 empty:
 FindClose $1
 done:
FunctionEnd
Section "PDF Solutionz"
 Call CheckDestination
 SetOutPath "$INSTDIR"
 File "build\PDF Solutionz.exe"
 File "build\pymupdf.exe"
 SetOutPath "$INSTDIR\app"
 File /r "build\app\*"
 SetOutPath "$INSTDIR"
 WriteUninstaller "$INSTDIR\Uninstall.exe"
 WriteRegStr HKCU "Software\PDFSolutionz" "Folder" "$INSTDIR"
 WriteRegStr HKCU "${KEY}" "DisplayName" "PDF Solutionz"
 WriteRegStr HKCU "${KEY}" "Publisher" "PDF Solutionz"
 WriteRegStr HKCU "${KEY}" "URLInfoAbout" "https://github.com/claritisoftek/PDF-Solutionz"
 WriteRegStr HKCU "${KEY}" "DisplayVersion" "2.0.0"
 WriteRegStr HKCU "${KEY}" "DisplayIcon" "$INSTDIR\PDF Solutionz.exe"
 WriteRegStr HKCU "${KEY}" "InstallLocation" "$INSTDIR"
 WriteRegStr HKCU "${KEY}" "UninstallString" '"$INSTDIR\Uninstall.exe"'
 WriteRegDWORD HKCU "${KEY}" "NoModify" 1
 WriteRegDWORD HKCU "${KEY}" "NoRepair" 1
 SectionGetSize 0 $0
 WriteRegDWORD HKCU "${KEY}" "EstimatedSize" $0
 CreateShortCut "$DESKTOP\PDF Solutionz.lnk" "$INSTDIR\PDF Solutionz.exe"
 CreateShortCut "$SMPROGRAMS\PDF Solutionz.lnk" "$INSTDIR\PDF Solutionz.exe"
SectionEnd
Section "Uninstall"
 SetShellVarContext current
 SetRegView 64
 ReadRegStr $0 HKCU "Software\PDFSolutionz" "Folder"
 StrCmp $0 $INSTDIR +3
 MessageBox MB_OK|MB_ICONEXCLAMATION "Run Uninstall.exe from your installed PDF Solutionz folder." /SD IDOK
 Abort
 ClearErrors
 Delete "$INSTDIR\PDF Solutionz.exe"
 IfErrors 0 +3
 MessageBox MB_OK|MB_ICONEXCLAMATION "Close PDF Solutionz and try uninstalling again." /SD IDOK
 Abort
 Delete "$INSTDIR\pymupdf.exe"
 Delete "$DESKTOP\PDF Solutionz.lnk"
 Delete "$SMPROGRAMS\PDF Solutionz.lnk"
 !include "checks\remove.nsh"
 DeleteRegKey HKCU "${KEY}"
 DeleteRegKey HKCU "Software\PDFSolutionz"
 Delete "$INSTDIR\Uninstall.exe"
 RMDir "$INSTDIR"
SectionEnd
