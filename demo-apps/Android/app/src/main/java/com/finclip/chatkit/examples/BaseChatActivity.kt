package com.finclip.chatkit.examples.base

import android.os.Bundle
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.finclip.chatkit.ChatKitConfiguration
import com.finclip.chatkit.examples.settings.ChatKitHelper
import com.finclip.chatkit.model.ConversationRecord
import com.finclip.chatkit.ui.ChatView
import com.finclip.chatkit.ui.ChatViewHeader
import kotlinx.coroutines.launch
import java.util.UUID

abstract class BaseChatActivity : AppCompatActivity() {

    abstract val agentId: UUID
    protected var chatView: ChatView? = null

    // UI State: The record currently being displayed.
    // Subclasses can access this to get the ID for sending messages.
    protected var currentRecord: ConversationRecord? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
    }

    protected fun setupBaseUI(
        containerId: Int,
        initialTitle: String = "AI Assistant",
        config: ChatKitConfiguration? = null
    ) {
        window.statusBarColor = ContextCompat.getColor(this, android.R.color.white)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = true
        supportActionBar?.hide()

        val container = findViewById<ViewGroup>(containerId)
        initializeChatSession(container, initialTitle, config)
    }

    private fun initializeChatSession(
        container: ViewGroup,
        title: String,
        config: ChatKitConfiguration?
    ) {
        lifecycleScope.launch {
            try {
                val coordinator = if (config != null) {
                    ChatKitHelper.createCoordinator(this@BaseChatActivity, config)
                } else {
                    ChatKitHelper.createCoordinator(this@BaseChatActivity)
                }

                val (record, _) = coordinator.startConversation(agentId, title)

                // Store the record so subclasses can use the ID
                currentRecord = record

                val view = ChatView(this@BaseChatActivity).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(ContextCompat.getColor(context, android.R.color.background_light))
                }

                container.addView(view)
                view.setup(record.id)

                view.onCloseRequested = { finish() }

                chatView = view

            } catch (e: Exception) {
                Toast.makeText(this@BaseChatActivity, "Error: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}