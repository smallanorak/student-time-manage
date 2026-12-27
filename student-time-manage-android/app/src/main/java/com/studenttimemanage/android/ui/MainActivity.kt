package com.studenttimemanage.android.ui

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.studenttimemanage.android.R
import com.studenttimemanage.android.data.Session

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Session.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_main)

        val welcome = findViewById<TextView>(R.id.welcomeText)
        val nickname = Session.nickname().ifBlank { "用户" }
        welcome.text = "你好，$nickname"

        findViewById<Button>(R.id.logoutBtn).setOnClickListener {
            Session.clear()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }
}
