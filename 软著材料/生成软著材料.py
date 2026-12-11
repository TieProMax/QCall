# -*- coding: utf-8 -*-
"""生成 QCall 软著申请材料：1) 源代码文档  2) 软件设计说明书
输出到当前目录的 软著材料/ 下。
"""
import os, glob, sys
from docx import Document
from docx.shared import Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))  # QCall 根目录
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "app", "src", "main")

LINES_PER_PAGE = 50
PAGES = 60  # 前30页 + 后30页

def collect_code_files():
    """按优先级收集源码文件：核心 kt 逻辑在前，界面/资源在后。"""
    kt = sorted(glob.glob(os.path.join(SRC, "java", "**", "*.kt"), recursive=True))
    xml = sorted(glob.glob(os.path.join(SRC, "res", "layout", "*.xml")))
    manifest = os.path.join(SRC, "AndroidManifest.xml")
    files = []
    if os.path.exists(manifest):
        files.append(manifest)
    files += kt + xml
    return files

def build_line_pool():
    """拼接所有源码行，去掉空行与纯注释空段，保证每页满 50 行。"""
    lines = []
    for f in collect_code_files():
        rel = os.path.relpath(f, ROOT)
        lines.append("// ===== 文件: %s =====" % rel.replace("\\", "/"))
        try:
            with open(f, encoding="utf-8", errors="ignore") as fp:
                for ln in fp:
                    ln = ln.rstrip()
                    if ln.strip() == "":
                        continue
                    lines.append(ln[:100])  # 截断超长行
        except Exception as e:
            lines.append("// 读取失败: %s" % e)
    return lines

def add_code_page(doc, chunk, page_no, total_pages):
    for ln in chunk:
        p = doc.add_paragraph()
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(0)
        p.paragraph_format.line_spacing = 1.0
        r = p.add_run(ln)
        r.font.name = "Consolas"
        r.font.size = Pt(9)
        # 中文字体
        from docx.oxml.ns import qn
        r._element.rPr.rFonts.set(qn("w:eastAsia"), "宋体")

def gen_source_doc():
    lines = build_line_pool()
    total_lines = len(lines)
    need = LINES_PER_PAGE * PAGES
    doc = Document()
    # 页边距
    for sec in doc.sections:
        sec.top_margin, sec.bottom_margin = Cm(2.2), Cm(2.2)
        sec.left_margin, sec.right_margin = Cm(2.4), Cm(2.4)

    # 标题页眉信息
    header = doc.sections[0].header
    hp = header.paragraphs[0]
    hp.text = "QCall模拟来电应用软件 V2.27  源代码文档"
    hp.alignment = WD_ALIGN_PARAGRAPH.CENTER
    hp.runs[0].font.size = Pt(9)

    if total_lines <= need:
        # 不足 60 页，全部提交
        chunks = [lines[i:i+LINES_PER_PAGE] for i in range(0, total_lines, LINES_PER_PAGE)]
    else:
        front = lines[: LINES_PER_PAGE * 30]
        back = lines[-LINES_PER_PAGE * 30 :]
        chunks = [front[i:i+LINES_PER_PAGE] for i in range(0, len(front), LINES_PER_PAGE)]
        chunks += [back[i:i+LINES_PER_PAGE] for i in range(0, len(back), LINES_PER_PAGE)]
        if len(front) < LINES_PER_PAGE * 30 and len(back) >= LINES_PER_PAGE * 30:
            # 前面不足时补后段（极少发生）
            pass

    for idx, chunk in enumerate(chunks, 1):
        if chunk and chunk[0].startswith("// ===== 文件"):
            pass
        else:
            chunk = ["(第 %d 页续)" % idx] + chunk
        add_code_page(doc, chunk, idx, len(chunks))
        if idx != len(chunks):
            doc.add_page_break()

    out = os.path.join(OUT, "软著材料", "QCall_源代码文档.docx")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    doc.save(out)
    print("源代码文档: %s （源码总行数 %d，共 %d 页）" % (out, total_lines, len(chunks)))

DESIGN_DOC = """QCall模拟来电应用软件 设计说明书

一、软件概述
QCall 是一款运行于 Android 6.0 及以上版本的本地工具应用，核心功能是在用户主动操作下，于本机屏幕呈现高度仿真的来电界面、通知横幅与短信内容，用于个人场景演示、会议脱身、社交缓冲等娱乐与实用目的。软件不接入运营商网络，不进行真实拨号或真实短信发送，全部数据仅保存在设备本地。

二、运行环境
1. 硬件环境：搭载 Android 6.0（API 23）及以上系统的智能手机，内存 2GB 以上。
2. 软件环境：Android OS 6.0 - 15；可选适配华为 EMUI/HarmonyOS、小米 MIUI/HyperOS 等主流定制系统。
3. 开发环境：Kotlin 2.x、Android Gradle Plugin 9.x、Jetpack Compose 声明式 UI 框架。

三、总体架构
软件采用单 Activity + Compose 导航的单模块架构，自上而下分为四层：
1. 表现层（ui 包）：基于 Jetpack Compose 实现的仪表盘、预设编辑、虚拟短信、设置等界面，遵循 Material 3 设计规范，支持深色模式与 36 种语言。
2. 业务层（根包）：FakeCallViewModel 持有全部状态，负责预设管理、触发调度与通话界面呈现的决策。
3. 服务层（service/util 包）：前台服务承载模拟通话的铃声播放、震动反馈与通知展示；精确闹钟（AlarmManager）负责定时触发；通知磁贴（TileService）与桌面快捷方式提供免开应用快捷入口。
4. 数据层（data 包）：以 SharedPreferences/DataStore 保存预设与偏好，无网络数据库、无云端同步。

四、模块设计
1. 来电模拟模块：根据用户预设的联系人、号码、延迟时长，经系统铃声通道播放铃声、震动并展示全屏来电界面；来电界面可切换为应用内全屏模式或系统通话账户模式（通过 TelecomManager 注册 CallAccount 实现，不修改系统通讯录数据）。
2. 短信模拟模块：应用可申请默认短信应用角色（ROLE_SMS），将用户编写的模拟短信以系统短信界面的形式呈现；该模块不调用任何对外发送短信的接口。
3. 定时触发模块：支持"立即 / 等一会 / 指定时间"三档调度，底层使用 setExactAndAllowWhileIdle 保证休眠状态下的准点触发，触发后经前台服务展示。
4. 更新检查模块：向 GitHub/Gitee 公开仓库的 Releases 接口发起匿名 GET 请求，比较版本号后提示更新；下载与安装仅在用户手动确认后进行，并对更新包进行签名 SHA-256 校验以防篡改。
5. 多语言模块：资源目录按 values-* 组织，默认英文并覆盖 35 种语言，界面文案随系统语言自动切换。

五、处理流程
用户创建预设 → 选择触发方式（立即/延时/定时）→ 应用登记闹钟或直接启动前台服务 → 到点后播放铃声/震动并弹出全屏来电界面 → 用户选择"接听"或"挂断"→ 结束后记录可随时删除。短信流程：用户编写模拟短信 → 应用以默认短信角色将其呈现于系统短信界面 → 用户可随时删除该记录。

六、安全设计
1. 全部用户数据存储于应用私有目录，卸载即删除；2. 不申请位置、相机、麦克风等与本功能无关的权限；3. 更新包强制校验签名指纹；4. 不包含统计、广告、推送等第三方 SDK。"""

def gen_design_doc():
    doc = Document()
    for sec in doc.sections:
        sec.top_margin, sec.bottom_margin = Cm(2.5), Cm(2.5)
        sec.left_margin, sec.right_margin = Cm(2.8), Cm(2.8)
    t = doc.add_paragraph()
    t.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = t.add_run("QCall模拟来电应用软件")
    r.font.size = Pt(22); r.font.bold = True
    t2 = doc.add_paragraph(); t2.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r2 = t2.add_run("设计说明书"); r2.font.size = Pt(18); r2.font.bold = True
    t3 = doc.add_paragraph(); t3.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r3 = t3.add_run("版本号：V2.27"); r3.font.size = Pt(12)
    doc.add_paragraph()
    for block in DESIGN_DOC.strip().split("\n\n"):
        text = block.strip()
        if text.startswith(("一、","二、","三、","四、","五、","六、")) and "。" not in text.split("\n")[0][:6]:
            p = doc.add_paragraph(); rr = p.add_run(text.split("\n")[0]); rr.font.bold = True; rr.font.size = Pt(14)
            rest = "\n".join(text.split("\n")[1:])
            if rest.strip():
                for sub in rest.split("\n"):
                    doc.add_paragraph(sub)
        else:
            lines = text.split("\n")
            for i, ln in enumerate(lines):
                p = doc.add_paragraph(ln.strip())
                if i == 0 and (ln.strip().startswith(("一、","二、","三、","四、","五、","六、"))):
                    p.runs[0].font.bold = True
    out = os.path.join(OUT, "软著材料", "QCall_设计说明书.docx")
    os.makedirs(os.path.dirname(out), exist_ok=True)
    doc.save(out)
    print("设计说明书: %s" % out)

if __name__ == "__main__":
    gen_source_doc()
    gen_design_doc()
    print("完成")
