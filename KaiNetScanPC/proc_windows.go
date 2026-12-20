//go:build windows

package main

import (
	"os/exec"
	"syscall"
)

// hide keeps helper programs (ping, tracert, ...) from flashing console windows.
func hide(c *exec.Cmd) *exec.Cmd {
	c.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000}
	return c
}
