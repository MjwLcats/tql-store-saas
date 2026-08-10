# Design QA — iOS 原生安全区

- Source visual truth: `C:\Users\NB\AppData\Local\Temp\codex-clipboard-5759ff93-905a-45df-b1c6-d5bbbcfe1f23.jpg`
- Browser-rendered implementation with the real local backend: `C:\Users\NB\.codex\visualizations\2026\08\10\019fe954-c456-7973-b460-78b80b834344\real-backend-home.png`
- Combined comparison: `C:\Users\NB\.codex\visualizations\2026\08\10\019fe954-c456-7973-b460-78b80b834344\ios-safe-area-comparison.png`
- Source pixels: 944 × 2048 px
- Implementation pixels / CSS viewport: 430 × 932 px
- Device scale factor: 1
- Density normalization: source was high-quality downsampled to 430 × 932 px before side-by-side comparison.
- State: logged-in home page. Login and task-list requests both returned HTTP 200 from the real local backend, and the task `半原创01` is rendered.

## Full-view comparison evidence

The earlier combined image is retained only as historical browser evidence and is not treated as native iOS proof. The current implementation reads native insets through `uni.getWindowInfo()` after `onReady`; the real-backend browser capture verifies the app-content hierarchy and data rendering, but not iOS system chrome.

## Focused region comparison evidence

No extra crop was needed: at 430 × 932 both the top status-bar/greeting boundary and the bottom tab-bar/safe-area boundary are readable in the full comparison. Native system glyph color cannot be judged from the browser capture; it is controlled by the platform call and remains part of native-device acceptance.

## Findings

- No actionable P0/P1/P2 browser-rendered layout mismatch remains in the real-backend home state.
- Verification blocker: a native iOS screenshot could not be captured. The project imports the UTS share plugin, while HBuilderX on Windows cannot run that plugin in the standard iOS base; the repository also has no cloud-built custom base. A custom iOS base is required for the final on-device visual pass.
- P3: the browser capture does not render the iOS system status icons. `uni.setNavigationBarColor` sets a white foreground on the blue home hero and a black foreground on light secondary tabs, but this still needs visual confirmation on the custom base.

## Required fidelity surfaces

- Fonts and typography: passed in browser; computed stack begins with `PingFang SC`, and the native iOS system fallback is PingFang for Chinese text.
- Spacing and layout rhythm: the tab body is 112rpx (64.2 CSS px at the tested viewport); native top and bottom insets are runtime values and still require on-device confirmation.
- Colors and tokens: passed for app content; brand blue, white summary surface, neutral background, and semantic task colors remain intact.
- Image quality and assets: not applicable to this home screen; no target image asset was replaced.
- Copy and content: passed against the real local backend; the one returned task is visible with its title, creation type, deadline, and status.
- Interactions and states: passed for login, home load, and switching to the Analysis tab.
- Accessibility/responsiveness: no overlap or clipped persistent control at 430 × 932; native status glyph contrast still needs the custom-base pass.

## Comparison history

1. Initial native evidence: greeting/date occupied the transparent iOS status-bar region and collided with the time and icons.
2. First fix: Web safe-area simulation passed, but HBuilderX 5.15 iOS compilation reported that `calc(rpx + var(--status-bar-height))` was unsupported. The result remained blocked.
3. Runtime-inset pass: status and Home Indicator spacing now use `uni.getWindowInfo()` values after `onReady`, avoiding the HBuilderX 5.15 CSS-variable defect. The home task loop was also changed from an inline `slice()` expression to a computed native-safe array.
4. Real-backend pass: a Vite same-origin `/api` proxy removed Web CORS interference; login and task-list calls returned 200 and `半原创01` rendered on the home page.

## Browser and compiler verification

- Browser path: Browser plugin not available; the previously approved local Playwright/Chrome fallback was used.
- Primary interactions: real login → home → real task list render.
- Geometry: viewport 430 × 932 px; tab body 64.2 px; browser safe-area inset 0 px as expected outside iOS.
- Console/page errors: no application errors; one unrelated missing development resource returned 404.
- Automated source tests: 14/14 passed.
- HBuilderX 5.15 Web compile: passed.
- HBuilderX 5.15 iOS compile: passed with no compile errors; one pre-existing `text-indent` compatibility warning remains in the detail-page video play control.
- Native run: blocked by missing UTS-enabled custom iOS base.

final result: blocked
