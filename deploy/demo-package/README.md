# 免安装演示包启动脚本模板

这些脚本用于组装 Gitee 下载版运行包（内置裁剪 JRE + H2，端口 8090）。

打包时把它们复制到运行包根目录，与 `app.jar`、`runtime/`、`data/`、`backups/` 同级：

- `start.bat`：启动服务；先轮询 `http://127.0.0.1:8090/api/health`，就绪后才打开浏览器，避免首次启动较慢时打开空白页。
- `stop.bat`：停止监听 8090 的演示服务。
- `reset.bat`：停止服务并清空 `data/`，下次启动重新播种演示数据。
- `backup.bat`：把 `data/` 复制到 `backups/data-时间戳`。

运行包不放进 git；源码、截图和 SHA256 放在 `发行版/`，运行包通过 Gitee Releases 分发。
