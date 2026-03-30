package com.example.speechtotexttranslator

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions

class MainActivity : AppCompatActivity() {

    private lateinit var speechRecognizer: SpeechRecognizer
    private lateinit var tvOriginal: TextView
    private lateinit var tvTranslated: TextView
    private lateinit var btnRecord: FloatingActionButton
    private lateinit var spinnerLanguage: Spinner
    private lateinit var progressBar: ProgressBar
    private var isRecording = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        tvOriginal = findViewById(R.id.tvOriginal)
        tvTranslated = findViewById(R.id.tvTranslated)
        btnRecord = findViewById(R.id.btnRecord)
        spinnerLanguage = findViewById(R.id.spinnerLanguage)
        progressBar = findViewById(R.id.progressBar)

        setupSpinner()
        checkPermissions()
        setupSpeechRecognizer()

        btnRecord.setOnClickListener {
            if (isRecording) stopRecording() else startRecording()
        }
    }

    private fun setupSpinner() {
        // Sử dụng mảng từ strings.xml đúng chuẩn tài liệu Lab 2
        val adapter = ArrayAdapter.createFromResource(
            this,
            R.array.languages_array,
            android.R.layout.simple_spinner_item
        )
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinnerLanguage.adapter = adapter

        // Tự động tải trước bộ dịch khi người dùng chọn ngôn ngữ
        spinnerLanguage.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>, view: View?, position: Int, id: Long) {
                prepareTranslatorModel(position)
            }
            override fun onNothingSelected(parent: AdapterView<*>) {}
        }
    }

    private fun getLanguageCode(position: Int): String {
        return when (position) {
            0 -> TranslateLanguage.ENGLISH
            1 -> TranslateLanguage.SPANISH
            2 -> TranslateLanguage.FRENCH
            3 -> TranslateLanguage.JAPANESE
            4 -> TranslateLanguage.KOREAN
            else -> TranslateLanguage.ENGLISH
        }
    }

    // Hàm tải trước mô hình để tăng tốc độ dịch trên máy ảo
    private fun prepareTranslatorModel(position: Int) {
        val targetLang = getLanguageCode(position)
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.VIETNAMESE)
            .setTargetLanguage(targetLang)
            .build()
        val translator = Translation.getClient(options)

        // Không bắt buộc Wifi để máy ảo tải nhanh hơn qua mạng máy tính
        val conditions = DownloadConditions.Builder().build()

        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                // Đã sẵn sàng
            }
    }

    private fun checkPermissions() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.RECORD_AUDIO), 1)
        }
    }

    private fun setupSpeechRecognizer() {
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { stopRecording() }

            override fun onError(error: Int) {
                stopRecording()
                tvOriginal.text = "Chạm vào Micro để nói..."
                if (error != SpeechRecognizer.ERROR_CLIENT) {
                    Toast.makeText(this@MainActivity, "Lỗi micro, thử lại nhé!", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                if (!matches.isNullOrEmpty()) {
                    val text = matches[0]
                    tvOriginal.text = text
                    translateText(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
    }

    private fun startRecording() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "vi-VN")
        }
        try {
            speechRecognizer.startListening(intent)
            isRecording = true
            btnRecord.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#EA4335"))
            tvOriginal.text = "Đang nghe..."
        } catch (e: Exception) {
            Toast.makeText(this, "Không khởi động được Micro", Toast.LENGTH_SHORT).show()
        }
    }

    private fun stopRecording() {
        try { speechRecognizer.stopListening() } catch (e: Exception) {}
        isRecording = false
        btnRecord.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#1967D2"))
    }

    private fun translateText(text: String) {
        val targetLang = getLanguageCode(spinnerLanguage.selectedItemPosition)
        val options = TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.VIETNAMESE)
            .setTargetLanguage(targetLang)
            .build()

        val translator = Translation.getClient(options)
        val conditions = DownloadConditions.Builder().build() // Tối ưu cho máy ảo

        tvTranslated.text = ""
        progressBar.visibility = View.VISIBLE
        btnRecord.isEnabled = false

        translator.downloadModelIfNeeded(conditions)
            .addOnSuccessListener {
                translator.translate(text)
                    .addOnSuccessListener { translatedText ->
                        tvTranslated.text = translatedText
                        progressBar.visibility = View.GONE
                        btnRecord.isEnabled = true
                    }
                    .addOnFailureListener {
                        tvTranslated.text = "Lỗi dịch thuật."
                        progressBar.visibility = View.GONE
                        btnRecord.isEnabled = true
                    }
            }
            .addOnFailureListener {
                Toast.makeText(this, "Lỗi tải bộ dịch", Toast.LENGTH_SHORT).show()
                progressBar.visibility = View.GONE
                btnRecord.isEnabled = true
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        speechRecognizer.destroy()
    }
}