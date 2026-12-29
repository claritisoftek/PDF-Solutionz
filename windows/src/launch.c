#ifndef UNICODE
#define UNICODE
#endif
#define _UNICODE
#include <windows.h>
#include <wchar.h>
#include <stdio.h>
#include <strsafe.h>
/* Both executables use their private runtime, independent of PATH. */
static WCHAR dir[32768], exe[32768], line[32768], data[32768];
static int run(WCHAR *args){
    DWORD n = GetModuleFileNameW(NULL,dir,32768);
    if (!n || n>=32768 || !wcsrchr(dir,L'\\')) return 1;
    *wcsrchr(dir,L'\\')=0;
    StringCchPrintfW(data,32768,L"%s\\app\\tessdata",dir);
    SetEnvironmentVariableW(L"TESSDATA_PREFIX",data);
#ifdef CONSOLE
    StringCchPrintfW(exe,32768,L"%s\\app\\runtime\\python.exe",dir);
    HRESULT ok=StringCchPrintfW(line,32768,L"\"%s\" -I -B -m pymupdf %s",exe,args);
#else
    StringCchPrintfW(exe,32768,L"%s\\app\\runtime\\pythonw.exe",dir);
    HRESULT ok=StringCchPrintfW(line,32768,L"\"%s\" -I -B \"%s\\app\\desktop.py\" %s",exe,dir,args);
#endif
    STARTUPINFOW si={0}; si.cb=sizeof(si);
    PROCESS_INFORMATION proc={0};
    if (FAILED(ok) || !CreateProcessW(exe,line,NULL,NULL,TRUE,0,NULL,NULL,&si,&proc)){
        MessageBoxW(NULL,L"Windows could not start the bundled runtime. Run PDF Solutionz Setup again to repair the installation.",L"PDF Solutionz",MB_ICONERROR);
        return 1;
    }
    CloseHandle(proc.hThread);
    WaitForSingleObject(proc.hProcess,INFINITE);
    DWORD result=1;
    GetExitCodeProcess(proc.hProcess,&result);
    CloseHandle(proc.hProcess);
    return (int)result;
}
#ifdef CONSOLE
int wmain(void) {
    WCHAR *p=GetCommandLineW();
    int quoted=0;
    while (*p) {
        if (*p==L'"') quoted=!quoted;
        if (!quoted && (*p==L' ' || *p==L'\t')) break;
        ++p;
    }
    return run(p);
}
#else
int WINAPI wWinMain(HINSTANCE a,HINSTANCE b,PWSTR raw,int show){return run(raw);}
#endif
