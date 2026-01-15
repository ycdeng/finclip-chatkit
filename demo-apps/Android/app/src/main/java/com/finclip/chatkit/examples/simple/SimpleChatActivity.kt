package com.finclip.chatkit.examples.simple

import android.os.Bundle
import android.widget.Toast
import com.finclip.chatkit.ChatKitConfiguration
import com.finclip.chatkit.ChatKitPromptStarterFactory
import com.finclip.chatkit.examples.R
import com.finclip.chatkit.examples.base.BaseChatActivity
import com.finclip.chatkit.examples.extensions.CalendarContextProvider
import java.util.UUID

class SimpleChatActivity : BaseChatActivity() {

    override val agentId: UUID = UUID.fromString("00000000-0000-0000-0000-000000000001")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_simple_chat)
        setupBaseUI(
            containerId = R.id.fragmentContainer,
            initialTitle = "AI Assistant",
            config = ChatKitConfiguration(
                promptStartersEnabled = true,
                promptStartersProvider = { ChatKitPromptStarterFactory.createExampleStarters() },
                composerContextProvider = listOf(CalendarContextProvider(this))
            )
        )
    }
}