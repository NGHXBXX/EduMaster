// EduMaster Windows 启动器
//
// 双击后在 exe 所在目录查找内置 JRE 与 jar，自动挑选可用端口启动服务，
// 等服务就绪后用默认浏览器打开页面。面向完全不懂电脑的用户：
// 没有黑窗口、没有命令行参数、不需要安装 Java。
//
// 构建（在 macOS/Linux 上交叉编译）：
//
//	GOOS=windows GOARCH=amd64 CGO_ENABLED=0 go build -ldflags "-H windowsgui -s -w" -o EduMaster.exe .
package main

import (
	"fmt"
	"net"
	"os"
	"os/exec"
	"path/filepath"
	"strconv"
	"strings"
	"syscall"
	"time"
)

const (
	jarName  = "EduMaster.jar"
	portFile = "server.port"
)

// userError 用 Windows 弹窗把错误展示给小白用户，避免"双击没反应"。
func userError(msg string) {
	cmd := exec.Command("rundll32", "user32.dll,MessageBoxA",
		fmt.Sprintf("EduMaster 启动失败：\n\n%s\n\n请确认已把压缩包完整解压后再双击 EduMaster.exe。", msg),
		"EduMaster", "0x10")
	_ = cmd.Run()
}

func dialOK(port int) bool {
	conn, err := net.DialTimeout("tcp", "127.0.0.1:"+strconv.Itoa(port), 500*time.Millisecond)
	if err != nil {
		return false
	}
	_ = conn.Close()
	return true
}

// runningPort 读取上次启动写入的端口文件；服务仍在运行则复用，避免重复起进程。
func runningPort(dir string) (int, bool) {
	raw, err := os.ReadFile(filepath.Join(dir, portFile))
	if err != nil {
		return 0, false
	}
	port, err := strconv.Atoi(strings.TrimSpace(string(raw)))
	if err != nil || port <= 0 {
		return 0, false
	}
	return port, dialOK(port)
}

func freePort() int {
	for port := 8080; port <= 8090; port++ {
		if !dialOK(port) {
			listener, err := net.Listen("tcp", "127.0.0.1:"+strconv.Itoa(port))
			if err == nil {
				_ = listener.Close()
				return port
			}
		}
	}
	return 8080
}

func openBrowser(url string) {
	_ = exec.Command("rundll32", "url.dll,FileProtocolHandler", url).Start()
}

// pdfFont 决定 PDF 导出用的中文字体：
// 优先用包内自带的 Noto Sans SC（渲染效果已固定），其次用 Windows 系统里的 TTF 中文字体，
// 都没有则返回空串（PDF 中文可能显示异常，其余功能不受影响）。
func pdfFont(dir string) string {
	if p := filepath.Join(dir, "fonts", "NotoSansSC-Regular.ttf"); fileExists(p) {
		return p
	}
	for _, system := range []string{
		`C:\Windows\Fonts\simhei.ttf`,  // 黑体
		`C:\Windows\Fonts\simkai.ttf`,  // 楷体
		`C:\Windows\Fonts\simfang.ttf`, // 仿宋
		`C:\Windows\Fonts\Deng.ttf`,    // 等线
	} {
		if fileExists(system) {
			return system
		}
	}
	return ""
}

func fileExists(path string) bool {
	info, err := os.Stat(path)
	return err == nil && !info.IsDir()
}

func portReady(port int, timeout time.Duration) bool {
	deadline := time.Now().Add(timeout)
	for time.Now().Before(deadline) {
		if dialOK(port) {
			return true
		}
		time.Sleep(500 * time.Millisecond)
	}
	return false
}

func main() {
	exe, err := os.Executable()
	if err != nil {
		userError("无法定位程序所在目录")
		return
	}
	dir := filepath.Dir(exe)

	// 已经在运行：直接再开一个浏览器标签，不重复启动服务
	if port, ok := runningPort(dir); ok {
		openBrowser("http://127.0.0.1:" + strconv.Itoa(port) + "/")
		return
	}

	java := filepath.Join(dir, "runtime", "bin", "javaw.exe")
	jar := filepath.Join(dir, jarName)
	config := filepath.Join(dir, "local.yml")

	if _, err := os.Stat(java); err != nil {
		userError("缺少运行环境文件 runtime\\bin\\javaw.exe")
		return
	}
	if _, err := os.Stat(jar); err != nil {
		userError("缺少主程序文件 " + jarName)
		return
	}
	if _, err := os.Stat(config); err != nil {
		userError("缺少配置文件 local.yml")
		return
	}

	port := freePort()
	// 只监听本机回环地址：避免 Windows 防火墙弹窗询问"是否允许访问网络"
	cmd := exec.Command(java, "-Xms64m", "-Xmx512m", "-Dfile.encoding=UTF-8",
		"-jar", jar,
		"--server.port="+strconv.Itoa(port),
		"--server.address=127.0.0.1")
	cmd.Dir = dir // 工作目录设为 exe 所在目录，application.yml 的 optional:file:./local.yml 才能读到
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true}
	if font := pdfFont(dir); font != "" {
		cmd.Env = append(os.Environ(), "PDF_FONT_PATH="+font)
	}
	if err := cmd.Start(); err != nil {
		userError("无法启动内置 Java 运行时：" + err.Error())
		return
	}
	_ = cmd.Process.Release() // 启动器退出后 java 继续在后台运行

	if !portReady(port, 60*time.Second) {
		userError("服务启动超时（60 秒）。可能是端口被占用或杀毒软件拦截，请重试。")
		return
	}
	_ = os.WriteFile(filepath.Join(dir, portFile), []byte(strconv.Itoa(port)), 0o644)
	openBrowser("http://127.0.0.1:" + strconv.Itoa(port) + "/")
}
