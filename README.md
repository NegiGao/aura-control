# Aura Control Public

[中文](#中文) · [日本語](#日本語)

An independent Android and local-web screen controller by [NegiGao](https://github.com/NegiGao), based on scrcpy. Intended for Android / Android XR devices, including compatible XREAL hardware. Not an official XREAL or Google product.

## Public edition

- **Current releases:** Android **0.61-public** (versionCode 11) and Mac/Web **3.12.12**. Download the public APK or Apple Silicon Mac ZIP from [GitHub Releases](https://github.com/NegiGao/aura-control/releases).
- Android 0.61-public unifies **User** (non-root) and **User Debug** firmware support into a single app with automatic firmware detection (`ro.build.type` + `su` probe) and an optional manual mode switch (`Auto / User Debug / User`) tucked into the Connect screen. On User builds, Maps XR, Gemini, Back, Launcher (`KEYCODE_ALL_APPS`), Recenter (`Meta+R`), Volume `−/+`, and single-tap dimming cycle (`KEYCODE_MACRO_1`) work without root while hiding root-only Arrange; on User Debug builds, all five-level volume/dimming, Arrange, and onboarding controls remain intact. It also adds a compact 5-button Maps XR group, standalone Chrome with custom URL open/save, de-duplicated controls, and a pinned status/feedback banner under the top telemetry bar.
- Android 0.56-public introduced the XREAL-inspired spatial UI, adaptive AR-sunglasses cast/control launcher icon, smooth screen/panel transitions (honoring Android's Remove animations setting), illustrated quality/frame-rate options, undoable saved-device removal, multi-WLAN (`wlan0`/`wlan1`) USB→Wi-Fi bootstrap, lower-allocation media decoding, and bounded `diag.log` rotation.
- Android shows the USB/Wi-Fi options as soon as the controller receives USB access permission. In landscape casting, the collapsed right sidebar fits strictly inside the natural black area next to the 16:10 video without covering it, showing connection state, resolution, FPS, bitrate, AURA Puck surface temperature, Puck battery, and Puck Wi-Fi status when reported by the device.
- On both editions, USB projection defaults to low quality (about 800p on AURA) and a 60 fps cap. Choose 30/60 fps and a different resolution before casting. Web USB MP4 recording respects these settings.
- Mac/Web discovers AURA on the active WLAN instead of assuming `wlan0`. It supports rediscovery at a new IP or an authorized wireless ADB port, checks the physical serial before reconnecting, and does not restart an active USB projection to set up Wi-Fi. Wireless debugging still requires device authorization.
- Android handset controller: USB/OTG and supported Wi-Fi ADB connections, video/audio forwarding, external-display output and on-device controls.
- Local web controller: three independent device slots, USB/Wi-Fi selection, quality/frame-rate options, MP4 recording and recording-folder access.
- Web 3.12.8 restarts a Wi-Fi projection that exits unexpectedly. Recovery matches the hardware serial when the device can be rediscovered, even if its IP changes. After an 18-second Wi-Fi grace period it tries the same device over USB if available; it does not automatically leave a successful USB fallback. Stop cancels recovery. An active recording resumes in a new MP4 file; footage during the outage is not recovered. This does not detect a frozen picture while scrcpy is still running.
- Original 0.49 controls and layout are retained: global 15-minute timer, independent app timers, Maps XR tutorial/landmarks, Gemini ON/OFF, volume, five-level transparency, launcher, arrange/recenter and five-app workset. YouTube XR, Maps 2D/XR and Gemini launch shortcuts remain; the Melody, HoloModels, Demeo, BRINK and Sock Puppet launch buttons are removed. Apps must already be installed on the controlled device. This repository does **not** distribute those apps.
- The web URL input, Open, Save and saved-site dropdown remain. The first-run saved-site list is empty. Bookmarks stay in your browser; no sample bookmarks or device records are shipped.
- XR controls use the original 0.49 device commands, some requiring `su 0` / compatible development firmware. Do not assume these controls work on stock firmware or arbitrary Android devices. Maps XR's tutorial control resets onboarding preferences after creating a backup; normal/landmark launch marks onboarding complete. These actions intentionally change the selected app's tutorial state.

## Isolation

The public Android ID is `dev.negigao.auracontrol.publicapp`. It can coexist with other controller editions without importing their app data. The web server uses `127.0.0.1:8775`, separate browser-storage keys and a separate `Aura Control Public` data directory. Original/private project history is not included.

## Android build

Requirements: JDK 17, Android SDK 35 and an Android 8+ controller phone supporting the required USB host/display features.

```sh
cd android
./gradlew testDebugUnitTest assembleDebug
```

The development APK is `android/app/build/outputs/apk/debug/app-debug.apk`. This is a debug build, not a production-store release. Use your own private release signing key for a distributed release; never commit signing keys or ADB identity keys. A different signing key cannot update an existing installation without removing it.

The bundled Android scrcpy server is the unmodified official v4.1 artifact. See `THIRD_PARTY_NOTICES.md`. TLS wireless-debugging pairing is device/build dependent; USB setup is the main bootstrap path. External-display support depends on the phone's hardware and Android firmware.

## Local web use on macOS

Install Python 3, scrcpy and Android platform tools. With Homebrew:

```sh
brew install scrcpy android-platform-tools
cd web
python3 server.py
```

Open **http://127.0.0.1:8775/** in a browser, not `index.html` as a local file. The server must stay running. `web/start.command` checks prerequisites and starts it.

Optional environment variables: `AURA_ADB`, `AURA_SCRCPY`, `AURA_SCRCPY_SERVER`, `AURA_CONTROL_PORT`, `AURA_PUBLIC_DATA_DIR`. Recordings and logs default to `~/Library/Application Support/Aura Control Public/`. No old recordings or logs are included.

## Connect safely

1. Enable developer options and USB debugging on the **controlled** device. Accept its debugging authorization prompt.
2. Use a data-capable cable and a USB host-capable port on the controller. A charging-only port/cable will not work.
3. For Wi-Fi, use a trusted shared network and the device's actual ADB address/port. USB can bootstrap supported TCP/IP ADB. Android's TLS wireless debugging uses different pairing/connection ports; do not assume they are always 5555.
4. Select the intended device in each web slot before controlling apps. Computer audio is limited to one active source at a time.
5. Disconnect/revoke debugging when finished. Do not expose the web port or ADB port to the Internet. Only use devices and app accounts you are authorized to control.

## Tests

```sh
python3 -m unittest discover -s web -p 'test_*.py'
cd android && ./gradlew testDebugUnitTest
```

The browser regression test uses mocked devices and requests only; it never contacts a real headset. Install Playwright in your development environment and run `node web/test_public_browser.cjs`. The optional `AURA_PLAYWRIGHT` environment variable selects an installed Playwright module.

Automated tests and a successful build are not proof of real headset rendering, app availability, account access, audio routing or external-display compatibility. Test these on your actual hardware.

## Attribution and licenses

Android client foundation: [feggaa/scrcpy-android](https://github.com/feggaa/scrcpy-android), by Laid Feggaa (Rabi3), under the MIT license retained in `android/LICENSE`. scrcpy server: [Genymobile/scrcpy](https://github.com/Genymobile/scrcpy), Apache-2.0. License texts and artifact provenance are retained. Google and XREAL names and the Maps/YouTube shortcut icons belong to their respective owners and identify the launch target only, not endorsement. No Google app binaries are bundled.

Public source availability does not remove third-party license obligations. The standalone web code has no additional root-level license grant selected yet.

## 中文

这是 NegiGao 的个人独立公开版，不是 XREAL / Google 官方产品。当前版本：**安卓 0.61-public、Mac／Web 3.12.12**。[下载公开版 APK 或 Mac 安装包](https://github.com/NegiGao/aura-control/releases)。公开版按钮与布局保留，不包含内部演示应用、旧收藏、设备记录或日志。

安卓 0.61-public 将 **User 版（无 root）** 与 **User Debug 版** 合并为单一应用，连接时自动检测目标设备固件并切换对应界面与命令（同时在「新建连接」二级页提供 `自动识别 / User Debug / User` 手动切换）：在 User 版上无需 root 即可使用 Maps XR、Gemini、返回、启动器、重置中心点、音量 `−/+` 与单键切换透光，并自动隐藏系统限制的「排列 APP」；在 User Debug 版上完整保留五档精准音量、五档透光、排列 APP 与新手引导重置。同时新增紧凑 5 键 Maps XR 组、Chrome 独立启动与自定义网址打开/保存列表、清理重复按钮，并将操作成功/失败提示固定在顶部状态栏下方。

安卓 0.56-public 升级为深空光学风格界面与自适应 AR 墨镜投屏手控图标，加入页面切换/侧栏展开等交互动效（遵循系统“移除动画”设置）与图文结合的初始画质/帧率选项；横屏投屏默认态在画面右侧黑区内展示连接状态、分辨率、FPS、码率、Puck 估算温度、Puck 电量与联网状态，不遮挡 16:10 投屏画面。同时优化了多 WLAN 接口（含 `wlan1`）USB→Wi-Fi 引导、音视频解码缓冲复用、日志轮转与设备删除撤销提示。允许 USB 访问后当前页面仍直接显示 USB／Wi-Fi 投屏选项；两端 USB 默认低画质（AURA 约 800p）／60fps 上限，可改分辨率或选 30fps，网页 USB 录像也使用所选规格。网页会检查实际 Wi-Fi 接口（包括 `wlan1`），并在重新连接前核对设备序号。

网页投屏异常退出后，若能重新发现设备，即使 IP 变了也会按硬件序号尝试恢复同一台设备的 Wi-Fi 投屏；约 18 秒仍未恢复时优先尝试同一台设备的 USB。切到 USB 后不会自动跳回 Wi-Fi，点击「停止」会取消恢复。录像恢复时会另存一段 MP4，断线期间的画面无法补回。投屏进程未退出的画面冻结不在此功能范围内。

公开 APK 的版本码为 11；同一签名的旧公开版（0.49-public / 0.53-public / 0.56-public 等）可直接覆盖安装，内部版无需卸载。部分 User Debug 专属操作（五档精准音量/透光、排列 APP、Maps XR 引导重置）需要兼容开发固件和 `su 0` 权限，User 版会自动切换为无 root 兼容模式。

手机使用独立应用 ID；网页使用独立端口 `8775`、数据目录和收藏键，不会读取其他版本的数据。网页的“输入网址／打开／保存／下拉选择”保留，首次启动列表为空。Google APP 必须已安装在被控设备上。

被控设备需要开启开发者模式、USB 调试并允许连接。无线连接需可信局域网；不要把 ADB 或控制网页暴露到公网。手机 USB 主机能力、外接显示与无线配对支持因机型而异。启动网页时需保持 Python 后台运行，不能只双击 HTML 文件。

## 日本語

NegiGao による個人の独立公開版です。XREAL / Google の公式製品ではありません。現在のバージョンは **Android 0.61-public、Mac／Web 3.12.12** です。[公開版 APK／Mac 版のダウンロード](https://github.com/NegiGao/aura-control/releases)。公開版のレイアウトと操作ボタンを維持し、社内向けデモ、保存済みサイト、端末記録、ログは含みません。

Android 0.61-public では、**User 版（非 root）**と **User Debug 版**を 1 つのアプリに統合し、接続時に端末ファームウェアを自動判別して操作画面とコマンドを切り替えます（手動切替は「新しい接続」画面に格納）。User 版では root なしで Maps XR・Gemini・戻る・ランチャー・中心リセット・音量 `−/+`・単ボタン透光切替に対応し、制限対象の「アプリを整列」を自動非表示にします。User Debug 版では 5 段階音量・5 段階調光・アプリ整列・ガイド初期化を従来どおり維持します。さらにコンパクトな Maps XR 5 ボタン組、Chrome 単体起動＋カスタム URL 開く／保存機能、重複ボタン整理、上部ステータス欄直下に固定表示される実行結果バナーを追加しました。

Android 0.56-public では、深みのあるダーク系 UI と AR サングラス＋投影操作モチーフのアダプティブアイコンへ刷新し、画面遷移・サイドパネル展開などのモーション（端末の「アニメーションを削除」設定に追従）とアイコン付き画質・フレームレート選択を追加しました。横画面の通常投影時は、16:10 映像を遮らない右側の余白エリアに、接続状態・解像度・FPS・ビットレート・Puck 推定表面温度・Puck バッテリー残量・Puck Wi-Fi 接続状態を表示します。あわせて `wlan1` を含むアクティブな Wi-Fi インターフェース検出、映像・音声デコード時のバッファ再利用、ログサイズ制限、保存端末の誤削除防止（元に戻す）にも対応しました。両方の USB 投影は低画質（AURA では約 800p）／上限 60fps が初期値で、解像度と 30／60fps を変更できます。Web の USB 録画も選択した設定を使用します。Web の自動検出は `wlan1` など実際の Wi-Fi インターフェースを確認し、再接続時に同じ端末かをシリアル番号で照合します。

Web では Wi-Fi 投影が異常終了した場合、端末を再検出できれば、IP アドレスが変わってもシリアル番号で同一端末を確認して復旧を試みます。約18秒で復旧できない場合は同じ端末の USB 接続を優先します。USB に切り替えた後は自動で Wi-Fi に戻らず、「停止」で復旧を中止できます。録画の再開時は別の MP4 に保存され、切断中の映像は補完されません。投影プロセスが残ったまま映像が止まる場合は対象外です。

公開 APK の内部バージョンコードは 11 です。同じ署名で配布された旧公開版（0.49-public / 0.53-public / 0.56-public 等）からは上書きできます。5 段階の絶対値音量・調光やアプリ整列、Maps XR のガイド初期化には開発用ファームウェアと `su 0` 権限が必要ですが、User 版では自動的に非 root 互換操作へ切り替わります。

AndroidアプリID、Webのポート `8775`、保存領域は他の版と分離しています。URL入力・開く・保存・保存先一覧は維持し、初回の一覧は空です。対象アプリは操作先の端末に別途インストールしてください。

対象端末で開発者向けオプションとUSBデバッグを有効にし、接続を許可してください。信頼できるLANを使用し、ADBや操作サーバーをインターネットに公開しないでください。実機映像・音声・外部出力の互換性は各端末で確認が必要です。
