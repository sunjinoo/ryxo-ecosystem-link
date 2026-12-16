#!/usr/bin/env python3
"""Chinese rows for the keys Arabic carries and zh-CN does not, written from the English source.

The Arabic table is the reference: it is the owner's own language and the one kept complete. A key that exists there
and nowhere else in Chinese is a row the interface will fall back to English for, so each one is translated here in
the same register as the rest of the table - identifiers a person looks up (SPI_SETDESKWALLPAPER, WorkerW, OSHI,
JavaFX, DSX_PYTHON) stay as they are, and "supported" is 支持 and a theme is 主题, the words this table already uses.
"""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

CHINESE = [
    ' VRAM：驱动未公开占用率',
    '一个配置文件设定交给系统语音的语速和音高。不录音，也不上传任何内容。',
    'API 密钥',
    '此桌面未报告适配器',
    '全部皮肤',
    '在画布上排列面板，将其吸附到网格，调整图层顺序，撤销，并把布局导出为 JSON。这里编辑的是桌面的小组件布局，不会重排应用自身的页面。',
    '内置',
    '内置主题',
    '后台监听为可选，默认关闭。开启开关后，麦克风只用于查找这些语句；音频在本机转写，片段随即删除。',
    '自定义主题',
    '改变界面的每一个部分。',
    '仅改变 {0}；其余每个部分保持当前主题。',
    '关闭到托盘：此桌面不支持',
    '组合已应用',
    '组合已保存',
    '对话历史只在本次会话中保存在内存里，不会写入磁盘。',
    '自定义',
    '本应用的设计帮助。回答要么来自你用自己密钥配置的模型端点，要么来自本副本内置的预设助手；标记始终说明是哪一种。',
    '端点',
    '效果已开启',
    '效果已减弱',
    '所有元素',
    '安装任何内容之前，每个文件都会与发布者的校验和核对，文件以加密形式存放在应用旁边。',
    '完全支持',
    '给组合起一个名字，以便在你的列表中找到它。',
    'HKCU DWM 与 Personalize 的注册表值；任务栏需要重启 Explorer 才会生效。',
    '本版本包含',
    '已安装',
    'Java 桌面应用（JavaFX）。不是 Windows 原生二进制文件；参见兼容性矩阵。',
    'Java 路径',
    'Java 运行环境',
    'LaunchAgent',
    'Linux：桌面集成仅限于桌面环境所公开的部分',
    'Lisa 使用安装在本机的语言模型回答。对话上方的标记始终说明正在回答的引擎，操作卡片列出她能在 RYXO 内做什么。',
    'Lisa 控制的是本应用，不是操作系统。这些操作由 RYXO 自己执行，没有一个是 shell 命令。音乐方面，Lisa 告诉桌面音乐播放器做什么；那是播放器自身的媒体控制，不是对操作系统的控制。敏感操作会显示确切的参数并等待你同意，拒绝会作为拒绝如实报告。',
    '模型',
    '模型连接',
    '尚未打包',
    '此平台不支持',
    '需要名称',
    '本机没有向应用公开风扇传感器。',
    '操作系统未报告任何图形适配器。此机器上无法获取 GPU 占用率。',
    '没有设定地点，因此没有天气可显示。请在设置中设定一个。',
    '本机没有任何传感器响应，因此不显示数值，而不是给出猜测。',
    '未检测到',
    '没有任何可移植 API 公开它；本版本不会凭空编造',
    '本机的操作系统未报告此项',
    '当前没有播放内容。在 Spotify 或音乐中开始一首曲目，它就会出现在这里。',
    '通知区域：此桌面可用。关闭到托盘将从下次关闭窗口时生效。',
    '通知区域：此桌面不可用（{0}），因此窗口总是正常关闭。在 Windows 上，窗口关闭到通知区域，托盘菜单可重新打开或退出它。',
    '面板是布局占位符。当某类小组件在桌面页面上绑定到某个面板时，该面板才生效。',
    '部分支持',
    '从正在运行的应用中选择。关闭是温和的，并且总是先询问。系统、安全、驱动、音频、输入和辅助功能进程会被拒绝，反作弊程序从不触碰。',
    '本机未找到 Python，因此即使模型已就位，引擎也无法启动。请安装 Python 3.10 或更高版本，或设定 DSX_PYTHON。',
    'RYXO 安装时很小，按需增长。下面的每个部分说明它负责什么，',
    'RYXO 安装时很小，按需增长。下面的每个部分说明它负责什么、有多大、以什么许可发布，以及是否在本机上。未安装的内容仍作为选项显示在这里并给出获取方式，其文件以加密形式存放在应用旁边。',
    '通过 OSHI 从操作系统读取。系统未公开的内容一律标记为不可用。',
    '从操作系统读取。系统未公开的内容一律标记为不可用。',
    '通过 OSHI 每 {0} 秒从本机采样的真实计数器',
    '移除密钥',
    '只有你要求时才重新打开此前关闭的应用；无法恢复的内容会如实报告。',
    '由 OSHI 报告',
    '圆角、阴影和窗口不透明度由应用自身应用。JavaFX 无法模糊窗口背后的内容，因此文件将其记录为不可用，而不是假装可以。',
    'SIGTERM，强制应用拒绝列表',
    '保存密钥',
    '已应用单部分更改',
    '启动文件夹项',
    '以仅所有者权限保存在 ai.key 中',
    '支持',
    '系统状态变更',
    '主题编辑器',
    '主题库',
    '测试连接',
    '这不是 RYXO 自己的操作，因此没有执行任何内容。我控制的是本应用，不是操作系统。',
    '文件来自上面列出的两个仓库，会与发布者的校验和核对，并保存在应用自己的模型文件夹中。不会下载其他内容。',
    '密钥写入本应用数据文件夹中的 ai.key，只有你的用户账户可读。它从不写入日志，不会在此页面再次显示，也不会发送到上面端点以外的任何地方。留空则继续使用预设助手。',
    '没有端点、没有密钥、也没有网络路径：模型文件就在本机上，每个回答都在这里计算。',
    '本应用还没有 {0} 界面，因此无法在这里应用此更改。',
    '这是桌面主题本身，不是应用皮肤：它的壁纸、时钟、小组件、停靠栏和媒体播放器。时钟读取系统时间，日历读取真实日期，仪表使用与仪表板相同的采样器，播放器使用本机公开的媒体会话，可视化器使用输出的真实录音。系统不提供的内容一律显示为不可用。',
    '此平台不向用户程序公开 CPU 温度传感器。',
    '此机器上不可用',
    '不支持',
    '未报告 VRAM：驱动未公开占用率',
    '未报告 VRAM / 未知',
    '预设可以回答什么',
    '仅限 Windows 10；Windows 11 会忽略其中大部分',
    'Windows 8 及以上 IDesktopWallpaper COM 接口',
    'Windows 阻止第三方替换开始菜单，除非修改外壳；有意未尝试',
    '无边框、始终置顶的宿主，可选择挂接到 WorkerW。',
    '时钟',
    '取决于固件是否通过 WMI 公开它',
    '仅温和关闭，强制应用拒绝列表',
    '已安装但未运行',
    '锁屏',
    '线程多于处理器：工作将排队',
    '需要单独的渲染进程',
    '本机没有传感器来源公开它',
    '不可用作触发器；没有规则能基于它触发',
    '此平台不可用',
    '未实现：没有规则基于它触发，它列在这里而不是在编辑器中提供',
    '一个处理器',
    '打开的应用',
    '一个部分已更改',
    '多个部分已更改',
    '在 Windows 11 上只读',
    '需要注册外壳扩展',
    '由应用安排',
    '显示 {1} 个匹配皮肤中的 {0} 个，库中共 {2} 个',
    '任务栏',
    'Windows 桌面壁纸调用，SPI_SETDESKWALLPAPER',
    'Windows 前台窗口调用，与显示器矩形比较',
    'Windows 窗口属性调用，属性 20/34/35/36。Windows 不提供读取接口，因此恢复会回到系统默认值。',
    '上限大于此运行环境将使用的堆，因此永远不会触及',
    '此桌面没有为此公开任何公共 API',
    '未知',
    '此平台不支持',
    '用户',
    '唤醒词“{0}”——{1} 语音——{2}',
    '窗口框架',
    '在此运行环境将使用的堆内',
    '在此机器的处理器数量内',
    '{0} 项偏好',
    '{0} 项偏好',
    '{0} 条规则',
    '{0} 条规则',
]


def table(code):
    out = {}
    path = os.path.join(ROOT, "app/resources/i18n/%s.tsv" % code)
    for line in open(path, encoding="utf-8"):
        if "\t" in line and not line.startswith("#"):
            key, value = line.rstrip("\n").split("\t", 1)
            out[key] = value
    return out


def main():
    ar = table("ar")
    zh = table("zh-CN")
    missing = [k for k in ar if k not in zh]
    if len(missing) != len(CHINESE):
        print("the list has %d translations and %d keys are missing" % (len(CHINESE), len(missing)))
        return 1
    path = os.path.join(ROOT, "app/resources/i18n/zh-CN.tsv")
    text = open(path, encoding="utf-8").read()
    if not text.endswith("\n"):
        text += "\n"
    for key, value in zip(missing, CHINESE):
        text += key + "\t" + value + "\n"
    open(path, "w", encoding="utf-8").write(text)
    print("added %d Chinese rows" % len(missing))
    return 0


if __name__ == "__main__":
    sys.exit(main())
