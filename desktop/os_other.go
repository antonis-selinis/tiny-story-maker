//go:build !windows

package main

import (
	"fmt"
	"os"
	"os/exec"
)

func findBrowser() string {
	for _, n := range []string{"google-chrome", "microsoft-edge", "chromium", "chromium-browser"} {
		if p, err := exec.LookPath(n); err == nil {
			return p
		}
	}
	return firstThatExists("/Applications/Google Chrome.app/Contents/MacOS/Google Chrome", "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge")
}

func fail(msg string) {
	fmt.Fprintln(os.Stderr, msg)
	os.Exit(1)
}
