package main

import (
	"os"
	"path/filepath"
	"syscall"
	"unsafe"
)

func findBrowser() string {
	var p []string
	for _, app := range []string{`Microsoft\Edge\Application\msedge.exe`, `Google\Chrome\Application\chrome.exe`} {
		for _, v := range []string{"ProgramFiles(x86)", "ProgramFiles", "LocalAppData"} {
			if d := os.Getenv(v); d != "" {
				p = append(p, filepath.Join(d, app))
			}
		}
	}
	return firstThatExists(p...)
}

func fail(msg string) {
	t, _ := syscall.UTF16PtrFromString(msg)
	c, _ := syscall.UTF16PtrFromString("Tiny Story Maker")
	syscall.NewLazyDLL("user32.dll").NewProc("MessageBoxW").Call(0, uintptr(unsafe.Pointer(t)), uintptr(unsafe.Pointer(c)), 0x10)
	os.Exit(1)
}
