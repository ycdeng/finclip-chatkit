package com.finclip.chatkit.examples.context

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.finclip.chatkit.ChatKit
import com.finclip.chatkit.ChatKitConfiguration
import com.finclip.chatkit.context.ContextAugmentationConfig
import com.finclip.chatkit.context.ContextAugmenter
import com.finclip.chatkit.context.ConversationContextItem
import com.finclip.chatkit.examples.R
import com.finclip.chatkit.examples.base.BaseChatActivity
import com.finclip.chatkit.runtime.Conversation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class ContextProviderActivity : BaseChatActivity() {

    // 1. Define Agent ID
    override val agentId: UUID = UUID.fromString("00000000-0000-0000-0000-000000000001")

    // 2. Logic Components
    private val augmentationConfig = ContextAugmentationConfig(
        enabled = true,
        placement = ContextAugmentationConfig.Placement.BEFORE,
        maxContexts = 3
    )
    private val augmenter = ContextAugmenter(augmentationConfig)
    private var isProcessing = false

    // 3. UI References
    private lateinit var promptsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Set the layout defined above
        setContentView(R.layout.activity_context_provider)

        // Init Custom UI
        promptsContainer = findViewById(R.id.prompt_chips_container)
        setupPromptChips()

        // Init Base UI (This starts the chat in background)
        val config = ChatKitConfiguration(
            showWelcomeMessage = true,
            welcomeMessage = "🔧 Context Mode.\nTap the chips below to send messages with device status attached."
        )

        setupBaseUI(
            containerId = R.id.chat_container_view,
            initialTitle = "Context Chat",
            config = config
        )
    }

    private fun setupPromptChips() {
        val starters = listOf(
            "Device Status" to "What is my device status?",
            "Network" to "Check my network connection",
            "Full Context" to "Analyze my full context"
        )

        promptsContainer.removeAllViews()

        starters.forEach { (label, message) ->
            // Using the prompt starter layout resource from ChatKit or your local one
            val chipView = LayoutInflater.from(this).inflate(
                com.finclip.chatkit.R.layout.item_prompt_starter,
                promptsContainer,
                false
            )

            // Configure Chip UI
            chipView.findViewById<TextView>(com.finclip.chatkit.R.id.textTitle).text = label
            chipView.findViewById<TextView>(com.finclip.chatkit.R.id.textSubtitle).apply {
                text = message
                visibility = View.VISIBLE
            }

            chipView.setOnClickListener {
                sendAugmentedMessage(message)
            }

            promptsContainer.addView(chipView)
        }
    }

    /**
     * Logic to augment and send message.
     * Since we don't have a callback, we retrieve the conversation explicitly here.
     */
    private fun sendAugmentedMessage(text: String) {
        if (isProcessing) return

        // Check if Base Activity has finished initializing the record
        val recordId = currentRecord?.id
        if (recordId == null) {
            Toast.makeText(this, "Chat is initializing...", Toast.LENGTH_SHORT).show()
            return
        }

        isProcessing = true
        lifecycleScope.launch {
            try {
                // 1. Get Conversation Instance using the ID from Base
                val conversation = ChatKit.conversationManager.conversation(recordId)
                if (conversation == null) {
                    Toast.makeText(this@ContextProviderActivity, "Session not found", Toast.LENGTH_SHORT).show()
                    return@launch
                }

                // 2. Gather Context
                val contextItems = listOf(
                    getDeviceStateContext(),
                    getNetworkStatusContext()
                )

                // 3. Augment Message
                val augmentedText = augmenter.augment(text, contextItems)

                // 4. Send
                conversation.sendMessage(augmentedText)

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ContextProviderActivity, "Sent with ${contextItems.size} context items", Toast.LENGTH_SHORT).show()
                }

            } catch (e: Exception) {
                Toast.makeText(this@ContextProviderActivity, "Error: ${e.message}", Toast.LENGTH_SHORT).show()
            } finally {
                delay(500)
                isProcessing = false
            }
        }
    }

    // --- Context Helpers ---

    private fun getDeviceStateContext(): ConversationContextItem {
        val batteryStatus = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) (level * 100 / scale.toFloat()).toInt() else 0

        return ConversationContextItem(
            type = "device_info",
            displayName = "Device Info",
            localizedDescription = "Model: ${Build.MODEL}, Battery: $pct%"
        )
    }

    private fun getNetworkStatusContext(): ConversationContextItem {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val status = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            else -> "Unknown"
        }

        return ConversationContextItem(
            type = "network_info",
            displayName = "Network Info",
            localizedDescription = "Connection: $status"
        )
    }
}