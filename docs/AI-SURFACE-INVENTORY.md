# AI surface inventory, exported before removal from RYXO Desktop

Every class below is being removed from Desktop. This list exists so the AI product can be checked
against it before the code is gone. Generated from the source tree, not written from memory.

- **AiStatus** (com.dsx.ai.AiStatus.java, 196 lines). * What the AI can do on this machine right now, and why not when it cannot
  Used by: AiStateBar, AiStatusTest.
- **Assistant** (com.dsx.ai.Assistant.java, 105 lines). * Lisa answers from one place: the language model installed on this machine
  Used by: AppContext, AssistantView, LocalLlmTest, I18n, Preset.
- **ChatStore** (com.dsx.ai.ChatStore.java, 144 lines). * The single main conversation, written to disk on this machine
  Used by: AssistantView, PersonasTest, ChatMemoryTest, Assistant.
- **MemoryStore** (com.dsx.ai.MemoryStore.java, 142 lines). * What the assistant remembers between conversations: notes the user asked it to keep, stored on this machine * and searchable
  Used by: AssistantView, ChatMemoryTest, Assistant.
- **Personas** (com.dsx.ai.Personas.java, 226 lines). * The assistant's personas, their wake words and the languages it can speak, kept in a file rather than in the * code
  Used by: SettingsView, PersonasTest, Assistant.
- **Preset** (com.dsx.ai.Preset.java, 167 lines). * The preset assistant: deterministic rules over this build's real capabilities and the live counters
  Used by: Assistant.
- **SelfTest** (com.dsx.ai.SelfTest.java, 19 lines). Console check of the preset assistant's routing, run with: java -cp build/ryxo.jar com.dsx.ai.SelfTest
- **EngineManifest** (com.dsx.ai.llm.EngineManifest.java, 67 lines). * The three AI engines, with the sizes and checksums the publisher publishes for the files themselves
  Used by: ResourceLimitsTest, NetTest, AiStatusTest, ResourceLimits, Net, AiStatus.
- **LlmManifest** (com.dsx.ai.llm.LlmManifest.java, 59 lines). The models this build knows how to verify
  Used by: AssistantView, Assistant, Preset, LocalLlm.
- **LocalLlm** (com.dsx.ai.llm.LocalLlm.java, 259 lines). * A real local language model, run through the llama.cpp runtime this app ships beside itself
  Used by: LlmProbe, LocalLlmTest, Assistant.
- **AppCommandTools** (com.dsx.ai.tools.AppCommandTools.java, 265 lines). * The actions Lisa performs inside RYXO itself: pages, themes, skins, gaming mode, widgets, clipboard
  Used by: BuiltinTools.
- **BuiltinTools** (com.dsx.ai.tools.BuiltinTools.java, 100 lines). * The actions Lisa can actually take in RYXO today
  Used by: Shell.
- **Commands** (com.dsx.ai.tools.Commands.java, 150 lines). * Turns what the owner types or says into one of RYXO's own actions
  Used by: AssistantView, CommandTest.
- **RyxoTool** (com.dsx.ai.tools.RyxoTool.java, 48 lines). * One action Lisa may take inside RYXO
  Used by: AssistantView, CommandTest, ToolGateTest, BuiltinTools, ToolRegistry, AppCommandTools.
- **ToolRegistry** (com.dsx.ai.tools.ToolRegistry.java, 102 lines). * The list of actions Lisa may take, and the gate in front of them
  Used by: Shell, AssistantView, CommandTest, ToolGateTest, BuiltinTools, AppCommandTools.
- **CommandSpeechEngine** (com.dsx.voice.CommandSpeechEngine.java, 131 lines). * Speech through a command line engine that is already installed: espeak-ng or espeak on Linux, say on macOS, * and the System.Speech synthesiser that ships with Windows through PowerShell
  Used by: TtsEngines.
- **Microphone** (com.dsx.voice.Microphone.java, 106 lines). * Recording through the JDK's own audio input, so no external capture program is needed
  Used by: SpeechTest, VoiceService, RecognitionEngine.
- **RecognitionEngine** (com.dsx.voice.RecognitionEngine.java, 252 lines). * Speech recognition through a recogniser that is already installed on this machine
  Used by: AssistantView, SpeechTest, VoiceService.
- **SpeechEngine** (com.dsx.voice.SpeechEngine.java, 29 lines). * A speech engine this machine really has
  Used by: CommandSpeechEngine, VoiceService, TtsEngines, NamaaSpeechEngine.
- **Vad** (com.dsx.voice.Vad.java, 113 lines). * Voice activity detection: where speech starts and stops in a 16-bit mono recording
  Used by: SpeechTest.
- **VoiceProfile** (com.dsx.voice.VoiceProfile.java, 57 lines). * The six voices Lisa offers
  Used by: AssistantView, SpeechEngine, CommandSpeechEngine, VoiceService, NamaaSpeechEngine.
- **VoiceService** (com.dsx.voice.VoiceService.java, 220 lines). * Lisa's voice: which profile, which language, whether it may speak at all, and what it is doing right now
  Used by: AppContext, AssistantView.
- **WakeWord** (com.dsx.voice.WakeWord.java, 54 lines). * The wake word: what was said, which persona it was said to, and the command that followed
  Used by: SpeechTest.
- **ArabicTextNormalizer** (com.dsx.voice.tts.ArabicTextNormalizer.java, 150 lines). * Prepares text for an Arabic speech engine
  Used by: TtsTest, NamaaSpeechEngine.
- **NamaaModelManager** (com.dsx.voice.tts.NamaaModelManager.java, 171 lines). * Keeps the speech model as an optional component: it says what is installed and what is missing, verifies every * file against the publisher's checksum, downloads only when the owner asks for it, and removes the model w
  Used by: VoiceEnginePanel, AssistantView, TtsTest, TtsEngines, NamaaSpeechEngine.
- **NamaaSpeechEngine** (com.dsx.voice.tts.NamaaSpeechEngine.java, 312 lines). * Lisa speaking through NAMAA-Egyptian-TTS, locally
  Used by: VoiceEnginePanel, TtsTest, TtsEngines.
- **TtsComponent** (com.dsx.voice.tts.TtsComponent.java, 41 lines). * One file a speech model needs, with the size and checksum the publisher declares for it, and which repository it * comes from - a fine-tune and its base are two sources, and a manifest that blurs them would misreport a
  Used by: ComponentsView, VoiceEnginePanel, TtsModelManifest, NamaaModelManager.
- **TtsEngines** (com.dsx.voice.tts.TtsEngines.java, 22 lines). Chooses Lisa's speaking engine: NAMAA when it is installed and can start, the operating system voice otherwise.
  Used by: VoiceEnginePanel, VoiceService.
- **TtsModelManifest** (com.dsx.voice.tts.TtsModelManifest.java, 135 lines). * Everything a person is owed before a speech model is downloaded: what it is, how big it is, what it needs, who * made it, and under which licence
  Used by: ComponentsView, VoiceEnginePanel, AssistantView, TtsTest, TtsEngines, NamaaModelManager.

