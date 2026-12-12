import { useState } from "react";

type Item = { id: number; text: string; fav: boolean };

const initial: Item[] = [
  { id: 1, text: "https://github.com/your-name/ClipBall", fav: true },
  { id: 2, text: "明天下午三点开会，记得带上季度报表和笔记本电脑", fav: false },
  { id: 3, text: "SF1234567890123", fav: false },
  { id: 4, text: "npm install && npm run build", fav: true },
];

function PhoneDemo() {
  const [open, setOpen] = useState(false);
  const [tab, setTab] = useState<0 | 1>(0);
  const [items, setItems] = useState<Item[]>(initial);
  const [toast, setToast] = useState("");

  const say = (m: string) => {
    setToast(m);
    setTimeout(() => setToast(""), 1600);
  };
  const list = tab === 0 ? items : items.filter((i) => i.fav);

  return (
    <div className="relative mx-auto h-[560px] w-[280px] overflow-hidden rounded-[40px] border-[8px] border-neutral-900 bg-white shadow-2xl">
      {/* fake app behind */}
      <div className="p-5 pt-10 text-neutral-300">
        <div className="mb-3 h-3 w-24 rounded bg-neutral-100" />
        <div className="mb-2 h-2 w-full rounded bg-neutral-100" />
        <div className="mb-2 h-2 w-5/6 rounded bg-neutral-100" />
        <div className="mb-6 h-2 w-4/6 rounded bg-neutral-100" />
        <div className="h-28 w-full rounded-2xl bg-neutral-50" />
        <div className="mt-4 h-2 w-full rounded bg-neutral-100" />
        <div className="mt-2 h-2 w-3/5 rounded bg-neutral-100" />
      </div>

      {/* floating ball */}
      {!open && (
        <button
          onClick={() => setOpen(true)}
          aria-label="悬浮球"
          className="absolute right-0 top-[190px] flex h-12 w-12 items-center justify-center rounded-full bg-neutral-900/90 shadow-lg transition active:scale-90"
        >
          <span className="h-4 w-4 rounded-full bg-white/95" />
          <span className="absolute inset-0 animate-ping rounded-full bg-neutral-900/20" />
        </button>
      )}

      {/* panel */}
      {open && (
        <div
          className="absolute inset-0 flex items-center justify-center bg-black/40"
          onClick={() => setOpen(false)}
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="flex h-[72%] w-[90%] flex-col rounded-[22px] bg-white p-4 pb-2"
          >
            <div className="flex items-center gap-4">
              {(["历史", "收藏"] as const).map((t, i) => (
                <button
                  key={t}
                  onClick={() => setTab(i as 0 | 1)}
                  className={`text-lg font-bold ${tab === i ? "text-neutral-900" : "text-neutral-400"}`}
                >
                  {t}
                </button>
              ))}
              <button onClick={() => setOpen(false)} className="ml-auto text-neutral-400">
                ✕
              </button>
            </div>

            <div className="mt-3 flex-1 space-y-2 overflow-y-auto">
              {list.length === 0 && (
                <p className="pt-16 text-center text-xs leading-5 text-neutral-400">
                  还没有收藏
                  <br />
                  点击记录右侧的 ☆ 进行收藏
                </p>
              )}
              {list.map((it) => (
                <div
                  key={it.id}
                  onClick={() => {
                    say("已复制");
                    setOpen(false);
                  }}
                  className="flex cursor-pointer items-center rounded-2xl bg-neutral-100 py-1.5 pl-3.5 pr-1"
                >
                  <p className="line-clamp-3 flex-1 py-1.5 text-[13px] text-neutral-900">{it.text}</p>
                  <button
                    onClick={(e) => {
                      e.stopPropagation();
                      setItems((s) => s.map((x) => (x.id === it.id ? { ...x, fav: !x.fav } : x)));
                    }}
                    className={`px-2 py-2 text-xl ${it.fav ? "text-amber-500" : "text-neutral-400"}`}
                  >
                    {it.fav ? "★" : "☆"}
                  </button>
                  <button
                    onClick={(e) => {
                      e.stopPropagation();
                      setItems((s) => s.filter((x) => x.id !== it.id));
                    }}
                    className="px-2.5 py-2 text-xl text-neutral-400"
                  >
                    ×
                  </button>
                </div>
              ))}
            </div>

            <div className="flex items-center pt-2 text-[13px]">
              <button
                onClick={() => setItems((s) => s.filter((x) => x.fav))}
                className="py-2 pr-3 text-neutral-400"
              >
                清空历史
              </button>
              <button onClick={() => say("已恢复，新增 0 条收藏")} className="ml-auto px-3 py-2 text-neutral-900">
                云端恢复
              </button>
              <button
                onClick={() => say(`已上传 ${items.filter((i) => i.fav).length} 条收藏`)}
                className="rounded-full bg-neutral-900 px-4 py-1.5 font-bold text-white"
              >
                上传收藏
              </button>
            </div>
          </div>
        </div>
      )}

      {toast && (
        <div className="absolute bottom-10 left-1/2 -translate-x-1/2 rounded-full bg-neutral-800 px-4 py-2 text-xs text-white">
          {toast}
        </div>
      )}
    </div>
  );
}

const tree = `ClipBall/
├── .github/workflows/build-apk.yml   ← GitHub 自动打包
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
└── app/
    ├── build.gradle.kts
    └── src/main/
        ├── AndroidManifest.xml
        ├── res/ (图标、字符串)
        └── java/com/clipball/app/
            ├── MainActivity.kt      设置页 / WebDAV 配置
            ├── FloatingService.kt   悬浮球 + 剪切板面板
            ├── Store.kt             历史 / 收藏 本地存储
            └── WebDav.kt            WebDAV 上传 / 恢复`;

const steps = [
  ["下载并解压源码", "点击上方「下载源码」，解压得到完整的 Android 工程（含隐藏目录 .github）。"],
  ["推送到 GitHub", "新建一个仓库，把解压后的所有文件放在仓库根目录并 push 到 main 分支。"],
  ["等待工作流打包", "进入仓库 Actions → Build APK，约 3~5 分钟完成（也可手动 Run workflow）。"],
  ["下载 APK", "在运行详情底部 Artifacts 下载 ClipBall-apk，解压后安装 ClipBall-release.apk。"],
];

export default function App() {
  return (
    <div className="min-h-screen bg-white text-neutral-900">
      <header className="mx-auto flex max-w-5xl items-center justify-between px-6 py-6">
        <div className="flex items-center gap-2.5">
          <span className="flex h-8 w-8 items-center justify-center rounded-full bg-neutral-900">
            <span className="h-2.5 w-2.5 rounded-full bg-white" />
          </span>
          <span className="font-bold tracking-tight">ClipBall</span>
        </div>
        <a
          href="./ClipBall-android-source.zip"
          download
          className="rounded-full bg-neutral-900 px-5 py-2 text-sm font-medium text-white transition hover:bg-neutral-700"
        >
          下载源码
        </a>
      </header>

      <main className="mx-auto max-w-5xl px-6">
        {/* hero */}
        <section className="grid items-center gap-12 py-12 md:grid-cols-2 md:py-20">
          <div>
            <p className="mb-4 text-sm text-neutral-400">Android · Kotlin · 零依赖</p>
            <h1 className="text-4xl font-bold leading-tight tracking-tight md:text-5xl">
              一个悬浮球，
              <br />
              随时调出剪切板。
            </h1>
            <p className="mt-5 max-w-md leading-7 text-neutral-500">
              点击屏幕上的小球，即可查看剪切板历史；一键收藏常用内容，并通过 WebDAV 上传到你自己的网盘。
            </p>
            <div className="mt-8 flex flex-wrap gap-3">
              <a
                href="./ClipBall-android-source.zip"
                download
                className="rounded-full bg-neutral-900 px-6 py-3 text-sm font-medium text-white transition hover:bg-neutral-700"
              >
                下载完整源码 (.zip)
              </a>
              <a
                href="#build"
                className="rounded-full border border-neutral-200 px-6 py-3 text-sm font-medium transition hover:bg-neutral-50"
              >
                如何打包 APK
              </a>
            </div>
            <ul className="mt-10 grid grid-cols-2 gap-x-6 gap-y-3 text-sm text-neutral-600">
              {["悬浮球可拖动、自动吸边", "历史 / 收藏 双标签", "点击条目即复制", "WebDAV 上传 & 恢复收藏"].map((t) => (
                <li key={t} className="flex items-center gap-2">
                  <span className="h-1.5 w-1.5 rounded-full bg-neutral-900" />
                  {t}
                </li>
              ))}
            </ul>
          </div>

          <div>
            <PhoneDemo />
            <p className="mt-4 text-center text-xs text-neutral-400">↑ 交互预览：点击右侧的小球试试</p>
          </div>
        </section>

        {/* build */}
        <section id="build" className="border-t border-neutral-100 py-16">
          <h2 className="text-2xl font-bold tracking-tight">用 GitHub 工作流打包</h2>
          <p className="mt-2 text-neutral-500">无需本地安装 Android Studio。</p>
          <ol className="mt-8 grid gap-4 md:grid-cols-4">
            {steps.map(([t, d], i) => (
              <li key={t} className="rounded-2xl bg-neutral-50 p-5">
                <span className="text-sm font-bold text-neutral-300">0{i + 1}</span>
                <h3 className="mt-2 font-bold">{t}</h3>
                <p className="mt-2 text-sm leading-6 text-neutral-500">{d}</p>
              </li>
            ))}
          </ol>
          <p className="mt-6 text-sm text-neutral-500">
            想发布 Release：<code className="rounded bg-neutral-100 px-1.5 py-0.5">git tag v1.0.0 &amp;&amp; git push --tags</code>
            ，APK 会自动附加到 Release 页面。
          </p>
        </section>

        {/* structure */}
        <section className="border-t border-neutral-100 py-16">
          <h2 className="text-2xl font-bold tracking-tight">源码结构</h2>
          <pre className="mt-6 overflow-x-auto rounded-2xl bg-neutral-900 p-6 text-[13px] leading-6 text-neutral-200">
            {tree}
          </pre>
        </section>

        {/* notes */}
        <section className="border-t border-neutral-100 py-16">
          <h2 className="text-2xl font-bold tracking-tight">使用说明</h2>
          <div className="mt-6 grid gap-6 text-sm leading-7 text-neutral-600 md:grid-cols-3">
            <div>
              <h3 className="mb-1 font-bold text-neutral-900">权限</h3>
              首次打开授予「显示在其他应用上层」权限，然后点击「开启悬浮球」。
            </div>
            <div>
              <h3 className="mb-1 font-bold text-neutral-900">读取剪切板</h3>
              Android 10+ 禁止后台读取剪切板。本应用在点击悬浮球、面板获得焦点的瞬间读取，因此「复制 → 点球」即可记录。
            </div>
            <div>
              <h3 className="mb-1 font-bold text-neutral-900">WebDAV</h3>
              在应用内填写地址、账号、密码（坚果云 / Nextcloud / Alist 均可）。目录需提前存在，收藏保存为 clipball-favorites.json。
            </div>
          </div>
        </section>
      </main>

      <footer className="border-t border-neutral-100 py-8 text-center text-xs text-neutral-400">
        ClipBall · 简约悬浮剪切板
      </footer>
    </div>
  );
}
