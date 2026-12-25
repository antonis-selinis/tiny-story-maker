// Package web holds the page that every version of the app shows.
package web

import "embed"

//go:embed index.html fonts.css mp4-muxer.js
var Files embed.FS
