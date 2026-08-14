package com.example.audiostory

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.SoundPool
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.appcompat.app.AppCompatActivity
import android.widget.Button
import android.widget.EditText
import android.widget.Spinner
import android.widget.Switch
import android.widget.Toast
import java.util.Locale

class MainActivity : AppCompatActivity(), TextToSpeech.OnInitListener {

    private lateinit var tts: TextToSpeech
    private lateinit var soundPool: SoundPool
    private var mediaPlayer: MediaPlayer? = null
    private lateinit var audioManager: AudioManager

    // Screen reader accessible UI Elements
    private lateinit var etStoryText: EditText
    private lateinit var switchMode: Switch
    private lateinit var spinnerMusic: Spinner
    private lateinit var btnPlay: Button
    private lateinit var btnStop: Button

    // Sound effect mapping for soundboard and tags
    private val soundMap = HashMap<String, Int>()
    
    // Background Music Streaming Links (Royalty-free)
    private val musicMap = mapOf(
        "Suspense" to "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-1.mp3",
        "Calm" to "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-2.mp3",
        "Epic" to "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-3.mp3"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        tts = TextToSpeech(this, this)

        // Initialize SoundPool for instant sound effects
        soundPool = SoundPool.Builder().setMaxStreams(5).build()
        
        // Setup accessible view references
        etStoryText = findViewById(R.id.etStoryText)
        switchMode = findViewById(R.id.switchMode)
        spinnerMusic = findViewById(R.id.spinnerMusic)
        btnPlay = findViewById(R.id.btnPlay)
        btnStop = findViewById(R.id.btnStop)

        // Set explicit accessibility content descriptions for screen readers
        etStoryText.contentDescription = "Story input area. Type or paste story text with tags like bracket thunder bracket."
        switchMode.contentDescription = "Toggle automatic tag detection mode or manual soundboard mode."
        btnPlay.contentDescription = "Play story audio with music and effects."
        btnStop.contentDescription = "Stop story narration and background music."

        // Configure TextToSpeech progress listener for Audio Ducking
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                // Lower background music volume (Audio Ducking) when narrator speaks
                setMusicVolume(0.2f)
            }

            override fun onDone(utteranceId: String?) {
                // Restore background music volume when narration finishes
                setMusicVolume(0.8f)
            }

            override fun onError(utteranceId: String?) {
                setMusicVolume(0.8f)
            }
        })

        btnPlay.setOnClickListener {
            val text = etStoryText.text.toString()
            if (text.isNotEmpty()) {
                handleMusicSelection(text)
                processAndPlayStory(text)
            } else {
                Toast.makeText(this, "Please enter story text first.", Toast.LENGTH_SHORT).show()
            }
        }

        btnStop.setOnClickListener {
            stopAllAudio()
        }
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts.language = Locale.US
        }
    }

    private fun handleMusicSelection(text: String) {
        var selectedMood = spinnerMusic.selectedItem?.toString() ?: "None"

        // Automatic Sentiment / Mood Matching if enabled
        if (switchMode.isChecked) {
            val lowerText = text.lowercase()
            selectedMood = when {
                lowerText.contains("dark") || lowerText.contains("shadow") || lowerText.contains("night") -> "Suspense"
                lowerText.contains("peaceful") || lowerText.contains("quiet") || lowerText.contains("river") -> "Calm"
                lowerText.contains("battle") || lowerText.contains("hero") || lowerText.contains("dragon") -> "Epic"
                else -> selectedMood
            }
        }

        playBackgroundMusic(selectedMood)
    }

    private fun playBackgroundMusic(mood: String) {
        stopMusic()
        val url = musicMap[mood] ?: return

        mediaPlayer = MediaPlayer().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setDataSource(url)
            isLooping = true
            prepareAsync()
            setOnPreparedListener {
                setMusicVolume(0.8f)
                start()
            }
        }
    }

    private fun processAndPlayStory(storyText: String) {
        if (switchMode.isChecked) {
            // Automatic Mode: Split text by sound tags like [thunder] or [footsteps]
            val regex = "\\[(.*?)\\]".toRegex()
            val parts = storyText.split(regex)
            val matches = regex.findAll(storyText).map { it.groupValues[1] }.toList()

            for (i in parts.indices) {
                if (parts[i].isNotBlank()) {
                    tts.speak(parts[i], TextToSpeech.QUEUE_ADD, null, "utterance_$i")
                }
                if (i < matches.size) {
                    val soundTag = matches[i].lowercase()
                    // Trigger sound effect when tag is encountered
                    soundMap[soundTag]?.let { soundId ->
                        soundPool.play(soundId, 1.0f, 1.0f, 1, 0, 1.0f)
                    }
                }
            }
        } else {
            // Manual Mode: Speak story directly
            tts.speak(storyText, TextToSpeech.QUEUE_FLUSH, null, "manual_utterance")
        }
    }

    private fun setMusicVolume(volume: Float) {
        mediaPlayer?.setVolume(volume, volume)
    }

    private fun stopMusic() {
        mediaPlayer?.stop()
        mediaPlayer?.release()
        mediaPlayer = null
    }

    private fun stopAllAudio() {
        if (tts.isSpeaking) {
            tts.stop()
        }
        stopMusic()
    }

    override fun onDestroy() {
        stopAllAudio()
        tts.shutdown()
        soundPool.release()
        super.onDestroy()
    }
}
