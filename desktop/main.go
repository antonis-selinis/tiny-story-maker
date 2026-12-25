// Tiny Story Maker for the PC. It serves the page from inside the program, on
// this computer only, and shows it in an app window of Edge or Chrome.
package main

import (
	"io"
	"net"
	"net/http"
	"os"
	"os/exec"
	"path/filepath"
	"time"

	"tiny-story-maker/web"
)

// The port stays the same because the browser stores saved projects by address.
const (
	addr = "127.0.0.1:47823"
	id   = "tiny-story-maker"
)

func main() {
	browser := findBrowser()
	if browser == "" {
		fail("Microsoft Edge or Google Chrome is needed. Install one of them and try again.")
	}
	l, err := net.Listen("tcp", addr)
	if err != nil {
		if !alreadyRunning() {
			fail("Another program is using port 47823. Close it and try again.")
		}
	} else {
		go http.Serve(l, handler())
	}
	base, err := os.UserConfigDir()
	if err != nil {
		fail(err.Error())
	}
	args := []string{
		"--app=http://" + addr + "/",
		"--user-data-dir=" + filepath.Join(base, "TinyStoryMaker"),
		"--no-first-run", "--no-default-browser-check", "--disable-background-mode",
		"--window-size=1180,880",
	}
	// Runs until the window is closed.
	if err := exec.Command(browser, append(args, os.Args[1:]...)...).Run(); err != nil {
		if _, ok := err.(*exec.ExitError); !ok {
			fail("Could not open the window: " + err.Error())
		}
	}
}

func handler() http.Handler {
	files := http.FileServer(http.FS(web.Files))
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		if r.Host != addr { // no other site may reach it through a renamed host
			http.Error(w, "forbidden", http.StatusForbidden)
			return
		}
		if r.URL.Path == "/id" {
			io.WriteString(w, id)
			return
		}
		w.Header().Set("Cache-Control", "no-cache")
		files.ServeHTTP(w, r)
	})
}

func alreadyRunning() bool {
	c := http.Client{Timeout: 2 * time.Second}
	r, err := c.Get("http://" + addr + "/id")
	if err != nil {
		return false
	}
	defer r.Body.Close()
	b, _ := io.ReadAll(io.LimitReader(r.Body, 64))
	return string(b) == id
}

func firstThatExists(paths ...string) string {
	for _, p := range paths {
		if s, err := os.Stat(p); err == nil && !s.IsDir() {
			return p
		}
	}
	return ""
}
