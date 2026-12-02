package br.edu.librasfacil.finalapp.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.viewModels
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import br.edu.librasfacil.finalapp.BuildConfig
import br.edu.librasfacil.finalapp.databinding.ActivityMainBinding
import br.edu.librasfacil.finalapp.domain.Translation
import br.edu.librasfacil.finalapp.network.FastApiRepository
import br.edu.librasfacil.finalapp.network.DemoTranslationRepository
import br.edu.librasfacil.finalapp.player.AvatarState
import br.edu.librasfacil.finalapp.player.VLibrasPlayer
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var player: VLibrasPlayer
    private val model: TranslationViewModel by viewModels {
        viewModelFactory { initializer { TranslationViewModel(createSavedStateHandle(),
            if (BuildConfig.DEMO_MODE) DemoTranslationRepository() else FastApiRepository()) } }
    }
    private var rendering = false
    private var lastPlayedRequest = -1L
    private var avatar = AvatarState()
    private var expanded = false
    private var speedIndex = 1
    private val speeds = listOf(0.75, 1.0, 1.5)
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.demoNotice.visibility = if (BuildConfig.DEMO_MODE) View.VISIBLE else View.GONE
        WindowCompat.getInsetsController(window, binding.root).apply {
            isAppearanceLightStatusBars = true
            isAppearanceLightNavigationBars = true
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.scroll) { view, insets ->
            val system = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val keyboard = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.setPadding(system.left, system.top, system.right, maxOf(system.bottom, keyboard.bottom))
            insets
        }
        player = VLibrasPlayer(this, binding.playerHost) { state -> avatar = state; renderAvatar() }
        binding.sourceText.doAfterTextChanged { if (!rendering) model.edit(it?.toString().orEmpty()) }
        binding.translateButton.setOnClickListener { hideKeyboard(); model.submit(); it.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP) }
        binding.pasteButton.setOnClickListener {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString()
            if (text.isNullOrBlank()) Toast.makeText(this, "Nenhum texto para colar.", Toast.LENGTH_SHORT).show() else model.edit(text)
        }
        listOf(binding.phraseMorning, binding.phraseThanks, binding.phraseWhere).forEach { chip ->
            chip.setOnClickListener { model.edit(chip.text.toString()) }
        }
        binding.repeatButton.setOnClickListener { (model.state.value.result as? Translation.Success)?.let { player.play(it.gloss) } }
        binding.reloadAvatar.setOnClickListener { player.load() }
        binding.speedButton.setOnClickListener {
            speedIndex = (speedIndex + 1) % speeds.size
            player.setSpeed(speeds[speedIndex])
            binding.speedButton.text = "${speeds[speedIndex].toString().removeSuffix(".0")}×"
            binding.speedButton.contentDescription = "Velocidade da animação: ${speeds[speedIndex]} vezes"
        }
        binding.expandButton.setOnClickListener {
            expanded = !expanded
            binding.avatarStage.layoutParams = binding.avatarStage.layoutParams.apply { height = dp(if (expanded) 340 else 178) }
            binding.expandButton.contentDescription = if (expanded) "Reduzir avatar" else "Ampliar avatar nesta tela"
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) { model.state.collect(::render) }
        }
        player.load()
        // Rotation reuses the ViewModel; it must not repeat a POST for the same intent.
        if (savedInstanceState == null) receive(intent)
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); receive(intent) }
    private fun receive(intent: Intent) {
        val selected = when (intent.action) {
            Intent.ACTION_PROCESS_TEXT -> intent.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT)?.toString()
            Intent.ACTION_SEND -> if (intent.type == "text/plain") intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString() else null
            else -> null
        }
        if (selected != null) { hideKeyboard(); model.submit(selected) }
    }

    private fun render(state: TranslationUiState) = with(binding) {
        rendering = true
        if (sourceText.text.toString() != state.input) { sourceText.setText(state.input); sourceText.setSelection(state.input.length) }
        rendering = false
        val count = state.input.codePointCount(0, state.input.length)
        charCount.text = "$count/${BuildConfig.MAX_TEXT_CHARS}"
        charCount.setTextColor(Color.parseColor(if (count > BuildConfig.MAX_TEXT_CHARS) "#B44141" else "#7586A3"))
        sourceText.isEnabled = !state.loading
        pasteButton.isEnabled = !state.loading
        listOf(phraseMorning, phraseThanks, phraseWhere).forEach { it.isEnabled = !state.loading }
        translateButton.isEnabled = !state.loading
        translateButton.alpha = if (state.loading) 0.65f else 1f
        translateButton.text = if (state.loading) {
            if (BuildConfig.DEMO_MODE) "Preparando exemplo…" else "Consultando servidor…"
        } else "Traduzir para Libras"
        requestProgress.visibility = if (state.loading) View.VISIBLE else View.GONE
        val result = state.result
        val message = when {
            state.loading -> if (BuildConfig.DEMO_MODE) "Carregando um exemplo local, sem consultar o LLM."
                else "Consultando servidor… O modelo está preparando a tradução."
            state.error != null -> state.error
            result is Translation.Abstention -> result.reason
            result is Translation.Review -> result.reason
            result is Translation.Success -> "Tradução recebida. ${if (avatar.ready) "Reproduzindo em Libras." else "Aguardando o avatar carregar."}"
            else -> null
        }
        requestStatus.visibility = if (message == null) View.GONE else View.VISIBLE
        requestStatus.text = message
        requestStatus.setTextColor(Color.parseColor(if (state.error != null || result is Translation.Abstention || result is Translation.Review) "#A34B32" else "#365B93"))
        glossText.text = when (result) {
            is Translation.Success -> result.gloss
            is Translation.Review -> result.gloss
            is Translation.Abstention -> "Sem tradução para reproduzir"
            else -> if (state.loading) "Preparando tradução…" else "Aguardando frase…"
        }
        if (result is Translation.Success && lastPlayedRequest != state.requestId) {
            lastPlayedRequest = state.requestId
            player.play(result.gloss)
        } else if (result == null || result is Translation.Abstention || result is Translation.Review) {
            player.stop()
        }
        renderAvatar()
    }

    private fun renderAvatar() = with(binding) {
        avatarBadge.text = when {
            avatar.ready -> "Avatar · VLibras  • Pronto"
            avatar.phase == "error" -> "Avatar · Indisponível"
            else -> "Avatar · Carregando"
        }
        avatarBadge.setTextColor(Color.parseColor(if (avatar.ready) "#15875C" else "#526A90"))
        avatarPlaceholder.visibility = if (avatar.ready) View.GONE else View.VISIBLE
        avatarStatus.text = avatar.message
        reloadAvatar.visibility = if (avatar.phase == "error") View.VISIBLE else View.GONE
        repeatButton.isEnabled = avatar.ready && model.state.value.result is Translation.Success && !model.state.value.loading
        repeatButton.alpha = if (repeatButton.isEnabled) 1f else 0.35f
        if (model.state.value.result is Translation.Success && !model.state.value.loading) {
            requestStatus.text = when {
                avatar.phase == "error" -> "Glosa recebida. O avatar está indisponível; tente recarregá-lo."
                !avatar.ready -> "Glosa recebida. Aguardando o avatar carregar."
                avatar.phase == "playing" -> "Tradução recebida · sinalizando em Libras."
                else -> "Tradução recebida · você pode repetir a animação."
            }
        }
    }
    private fun hideKeyboard() { (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(binding.sourceText.windowToken, 0); binding.sourceText.clearFocus() }
    override fun onPause() { player.pause(); super.onPause() }
    override fun onResume() { super.onResume(); if (::player.isInitialized) player.resume() }
    override fun onDestroy() { player.release(); super.onDestroy() }
}
