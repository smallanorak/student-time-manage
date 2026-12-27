package com.studenttimemanage.android.ui

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.studenttimemanage.android.R
import com.studenttimemanage.android.data.Api
import com.studenttimemanage.android.data.ApiException
import com.studenttimemanage.android.data.Session
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Session.isLoggedIn()) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        setContentView(R.layout.activity_login)

        val phoneInput = findViewById<EditText>(R.id.phoneInput)
        val passwordInput = findViewById<EditText>(R.id.passwordInput)
        val nicknameInput = findViewById<EditText>(R.id.nicknameInput)
        val loginBtn = findViewById<Button>(R.id.loginBtn)

        loginBtn.setOnClickListener {
            val phone = phoneInput.text.toString().trim().ifBlank { null }
            val password = passwordInput.text.toString().trim().ifBlank { null }
            val nickname = nicknameInput.text.toString().trim().ifBlank { null }
            login(phone, password, nickname)
        }
    }

    private fun login(phone: String?, password: String?, nickname: String?) {
        lifecycleScope.launch {
            try {
                val auth = Api.loginAndroid(phone, password, nickname)
                val token = auth?.token.orEmpty()
                val user = auth?.user
                if (token.isBlank()) {
                    Toast.makeText(this@LoginActivity, "登录失败：未获取到凭证", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                Session.saveLogin(token, user, auth?.member)
                // 登录未回传 member 时，兜底拉成员列表匹配本人归属
                if (auth?.member == null) {
                    val members = Api.familyMembers()
                    val mine = members?.members?.firstOrNull { it.userId == Session.userId() }
                    if (mine != null) Session.saveMembership(mine)
                }
                startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                finish()
            } catch (e: ApiException) {
                Log.e("SMTM", "login ApiException code=${e.code}: ${e.message}", e)
                Toast.makeText(this@LoginActivity, e.message ?: "登录失败", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Log.e("SMTM", "login error: ${e.message}", e)
                Toast.makeText(this@LoginActivity, "网络异常：${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
