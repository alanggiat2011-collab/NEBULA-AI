# NEBULA AI 4.1.0 — Final source package

## App identity
- App name: **NEBULA AI**
- Version: **4.1.0**
- Developer: **zinzon**
- Launcher artwork: NEBULA “N” icon with density-specific raster assets and adaptive launcher icon resources.
- Navigation icons: one custom outline icon family (`NebulaIconView`) used across Home, Chat, History, Calendar, Settings, and floating-panel actions.

## Floating NEBULA Touch
The original single-tap solve behavior is preserved:
- **Tap once:** start screen capture and solve using the currently selected mode.
- **Tap while solving:** stop the active run; stale responses are ignored using a request token.
- **Long press:** open the answer/mode panel.
- **Drag:** move the floating control; release snaps it to the nearest screen edge and saves its position.
- **Idle/completed/error:** bright white multi-ring AssistiveTouch-style appearance.
- **Solving:** animated cyan/blue glow and pulse.
- **Complete:** result is committed to history, answer panel displays the final complete result, and the floating control returns to white idle state.

The quick menu keeps the existing actions: solve/stop, answer panel, image picker, AI Chat, settings, hide floating control, and copy result.

## Three answer modes
1. **Trắc nghiệm** — inventory all visible questions first, then solve detected multiple-choice questions.
2. **Tự luận** — inventory all visible questions first, then solve detected essay questions.
3. **Giải toàn bộ** — inventory the full page, solve every detected multiple-choice and essay item, validate question number/part coverage, and retry incomplete responses up to two additional passes.

The analyzer does not publish a partial answer. If unreadable questions remain or the returned answer set does not cover every inventory item, it displays an explanation asking for a clearer screenshot instead of presenting an incomplete result. The full-mode output is sorted by question number so mixed question types appear in page order.

## Chat/navigation fixes
- Chat is an immersive workspace: bottom navigation is hidden while Chat is open so taps/typing around the composer cannot accidentally switch to History or Settings.
- History, Home, Calendar, Settings, and API configuration remain accessible through the Chat drawer. API configuration is an explicit menu action; sending a message does not navigate away from Chat.
- API Key absence is shown inline in Chat with a retry instruction rather than automatic navigation.
- Keyboard Send action is handled by the Chat composer; the message is submitted in place.
- Defensive null checks were added for stored messages/history entries and calendar reminder records.
- Calendar PendingIntents now specify immutable flags on supported Android versions; notification uses the dedicated monochrome NEBULA status icon.

## API/model handling
- Gemini ListModels is queried dynamically and only Gemini chat-capable IDs are offered by the picker.
- If a cached model is no longer in the available Gemini list, preferences select a model from the validated cache.
- Chat history image attachments are passed to Gemini as inline image data.
- The default read timeout for homework analysis is 90 seconds to allow whole-page inventory and completion passes.
- API errors stay inside the current screen and do not silently redirect the user.

## UI and lifecycle
- Common custom icon family is used for primary navigation, Home shortcuts, Chat composer, answer panel, and floating menu.
- Floating button uses concentric translucent white glass rings when idle and animated blue-cyan rings while solving.
- Answer panel title animation is tied to attachment lifecycle and is cancelled when the panel is detached.
- Chat screen input hides the bottom navigation while the IME is active; Chat now keeps the full screen workspace.

## Validation performed in this environment
- Parsed all Android XML files successfully.
- Checked manifest component declarations against Java source classes.
- Checked Java syntax with `javac` parser mode; no syntax-like diagnostics were found. Full type checking cannot succeed here because Android SDK and Android JSON classes are not available to standalone `javac`.
- Verified PNG assets and ZIP CRC when packaging.

## Build status / limitation
A full Android Gradle build and device runtime test were **not run in this environment**. The project does not contain `gradle/wrapper/gradle-wrapper.jar`, and this environment does not have an Android SDK (`android.jar`) or an installed Gradle distribution. Open the project in Android Studio with the compatible Gradle/Android SDK configured and run `:app:assembleDebug`, then test on the target device.

Static validation is not a substitute for a successful Android build or device test.
