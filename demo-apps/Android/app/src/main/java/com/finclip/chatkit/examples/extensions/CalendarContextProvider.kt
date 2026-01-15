package com.finclip.chatkit.examples.extensions

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Color
import android.net.Uri
import android.provider.CalendarContract
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.finclip.convoui.Public.Context.FinConvoComposerContextProvider
import com.finclip.convoui.Public.Context.FinConvoContextEncoding
import com.finclip.convoui.Public.Context.FinConvoContextItem
import com.finclip.convoui.Public.Context.FinConvoContextItemEncoding
import com.finclip.convoui.Public.Context.FinConvoContextItemPreview
import org.json.JSONObject

/**
 * Calendar Context Provider
 * 
 * Provides calendar event collection functionality
 * iOS参考: CalendarContextProvider
 */
class CalendarContextProvider(
    private val context: Context
) : FinConvoComposerContextProvider {
    override val providerId = "chatkit.calendar"
    override val displayName = "Upcoming Event"
    override val iconName = "calendar"
    override val displayPriority = 90


    private val calendarProjection = arrayOf(
        CalendarContract.Events._ID,
        CalendarContract.Events.TITLE,
        CalendarContract.Events.EVENT_LOCATION,
        CalendarContract.Events.DESCRIPTION,
        CalendarContract.Events.DTSTART,
        CalendarContract.Events.DTEND,
        CalendarContract.Events.ALL_DAY
    )

    override fun isAvailable(): Boolean {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
        return hasPermission
    }
    
    override fun requiresUserConsent(): Boolean = true
    
    override fun requestPermission(
        context: Context,
        completion: (Boolean) -> Unit
    ) {
        // In real app, you would request permission from Activity
        completion(false)
    }
    
    override fun prepareForUse() {
        // Optional: prepare calendar access
    }
    
    override fun cleanup() {
        // Optional: cleanup resources
    }
    
    override fun validateContextItem(item: FinConvoContextItem): String? {
        if (item.contextType != "calendar_event") {
            return "Invalid context type"
        }
        
        val event = item.contextData as? CalendarEvent
        if (event == null) {
            return "Missing calendar event data"
        }
        
        return null
    }
    
    override fun localizedDisplayName(): String {
        return when (context.resources.configuration.locales[0].language) {
            "zh" -> "即将到来的事件"
            "en" -> "Upcoming Event"
            else -> displayName
        }
    }
    
    override fun localizedDescription(): String {
        return when (context.resources.configuration.locales[0].language) {
            "zh" -> "选择日历中的事件附加到对话"
            "en" -> "Select calendar events to attach to conversation"
            else -> "Select calendar events"
        }
    }
    
    override fun localizedDescriptionForItem(item: FinConvoContextItem): String {
        val event = item.contextData as? CalendarEvent
        return event?.summaryText() ?: item.displayName
    }
    
    override fun shouldUseContainerPanel(): Boolean = true
    
    override fun maximumAttachmentCount(): Int = 1
    
    override fun presentContextCollector(
        context: Context,
        completion: (FinConvoContextItem?) -> Unit
    ) {
        // Use collector view instead
        completion(null)
    }
    
    override fun createCollectorView(
        onConfirm: (FinConvoContextItem?) -> Unit
    ): View {
        return CalendarEventCollectorView(context, this, onConfirm)
    }
    
    override fun createDetailView(
        item: FinConvoContextItem,
        onDismiss: () -> Unit
    ): View {
        val event = item.contextData as? CalendarEvent
        return CalendarEventDetailView(context, event, onDismiss)
    }
    
    fun loadUpcomingEvents(): List<CalendarEvent> {
        val events = mutableListOf<CalendarEvent>()
        
        if (!isAvailable()) {
            return events
        }
        
        val uri: Uri = CalendarContract.Events.CONTENT_URI
        val selection = "(${CalendarContract.Events.DTSTART} >= ?)"
        val startTime = System.currentTimeMillis()
        val endTime = startTime + (30L * 24 * 60 * 60 * 1000) // 30 days
        val selectionArgs = arrayOf(startTime.toString())
        val sortOrder = "${CalendarContract.Events.DTSTART} ASC"
        
        try {
            val cursor: Cursor = context.contentResolver.query(
                uri,
                calendarProjection,
                selection,
                selectionArgs,
                sortOrder
            ) ?: return events
            
            cursor.use {
                while (it.moveToNext()) {
                    val event = CalendarEvent(
                        id = it.getLong(it.getColumnIndexOrThrow(CalendarContract.Events._ID)),
                        title = it.getString(it.getColumnIndexOrThrow(CalendarContract.Events.TITLE)) ?: "Untitled Event",
                        location = it.getString(it.getColumnIndexOrThrow(CalendarContract.Events.EVENT_LOCATION)),
                        notes = it.getString(it.getColumnIndexOrThrow(CalendarContract.Events.DESCRIPTION)),
                        startTime = it.getLong(it.getColumnIndexOrThrow(CalendarContract.Events.DTSTART)),
                        endTime = it.getLong(it.getColumnIndexOrThrow(CalendarContract.Events.DTEND)),
                        isAllDay = it.getInt(it.getColumnIndexOrThrow(CalendarContract.Events.ALL_DAY)) != 0
                    )
                    events.add(event)
                }
            }
        } catch (e: SecurityException) {
            e.printStackTrace()
        }
        
        return events
    }
    
    // Helper method to create calendar context item
    fun createCalendarItem(event: CalendarEvent): FinConvoContextItem {
        return FinConvoContextItem(
            contextType = "calendar_event",
            providerId = providerId,
            displayName = event.title,
            previewText = event.summaryText(),
            contextData = event,
            metadata = mapOf(
                "eventId" to event.id.toString(),
                "allDay" to event.isAllDay.toString(),
                "startTime" to event.startTime.toString(),
                "endTime" to event.endTime.toString()
            ),
            encodingHandler = CalendarEventEncoder(event),
            previewHandler = CalendarEventPreviewHandler(event)
        )
    }
    
    // Calendar Event data class
    data class CalendarEvent(
        val id: Long,
        val title: String,
        val location: String?,
        val notes: String?,
        val startTime: Long,
        val endTime: Long,
        val isAllDay: Boolean
    ) {
        fun summaryText(): String {
            val start = java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.MEDIUM,
                java.text.DateFormat.SHORT
            ).format(java.util.Date(startTime))
            
            return if (isAllDay) {
                "All day • $start"
            } else {
                val end = java.text.DateFormat.getDateTimeInstance(
                    java.text.DateFormat.MEDIUM,
                    java.text.DateFormat.SHORT
                ).format(java.util.Date(endTime))
                if (start == end) start else "$start → $end"
            }
        }
        
        fun getFormattedDateRange(): String = summaryText()
    }
    data class Payload(
        val identifier: String,
        val title: String,
        val location: String?,
        val notes: String?,
        val startDate: Long,
        val endDate: Long,
        val isAllDay: Boolean,
        val formattedDateRange: String
    )

    // Event encoder (matches iOS)
    inner class CalendarEventEncoder(
        private val event: CalendarEvent
    ) : FinConvoContextItemEncoding {

        override fun encodeForTransport(): ByteArray {
            val payload = Payload(
                identifier = event.id.toString(),
                title = event.title,
                location = event.location,
                notes = event.notes,
                startDate = event.startTime,
                endDate = event.endTime,
                isAllDay = event.isAllDay,
                formattedDateRange = event.summaryText()
            )
            
            val json = JSONObject().apply {
                put("identifier", payload.identifier)
                put("title", payload.title)
                put("location", payload.location)
                put("notes", payload.notes)
                put("startDate", payload.startDate)
                put("endDate", payload.endDate)
                put("isAllDay", payload.isAllDay)
                put("formattedDateRange", payload.formattedDateRange)
            }
            
            return json.toString().toByteArray(Charsets.UTF_8)
        }
        
        override fun encodingRepresentation() = FinConvoContextEncoding.JSON
        
        override fun encodingMetadata(): Map<String, String> {
            val metadata = mutableMapOf(
                "localizedDescription" to event.summaryText(),
                "allDay" to event.isAllDay.toString(),
                "startDate" to event.startTime.toString(),
                "endDate" to event.endTime.toString()
            )
            
            event.location?.let {
                metadata["location"] = it
            }
            
            return metadata
        }
    }
    
    // Preview handler (matches iOS)
    inner class CalendarEventPreviewHandler(
        private val event: CalendarEvent
    ) : FinConvoContextItemPreview {
        
        override fun createPreviewView(onRemove: () -> Unit): View {
            val container = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                setBackgroundColor(Color.parseColor("#E8F5E9")) // Light green
                setPadding(12, 8, 12, 8)
                
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    setMargins(8, 8, 8, 8)
                }
                
                // Round corners (requires background drawable in real app)
                setOnClickListener { onRemove() }
            }
            
            // Calendar icon
            val icon = TextView(context).apply {
                text = "📅"
                textSize = 20f
                setPadding(0, 0, 12, 0)
            }
            container.addView(icon)
            
            // Title and time
            val textContainer = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    0,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    1.0f
                )
            }
            
            val titleView = TextView(context).apply {
                text = event.title
                textSize = 14f
                setTextColor(Color.BLACK)
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
            textContainer.addView(titleView)
            
            val timeView = TextView(context).apply {
                text = event.summaryText()
                textSize = 12f
                setTextColor(Color.GRAY)
            }
            textContainer.addView(timeView)
            
            container.addView(textContainer)
            
            // Remove button
            val removeButton = Button(context).apply {
                text = "✕"
                textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
                setPadding(8, 8, 8, 8)
                setOnClickListener { onRemove() }
            }
            container.addView(removeButton)
            
            return container
        }
    }
}

// Collector View (matches iOS CalendarEventCollectorView)
class CalendarEventCollectorView(
    private val context: Context,
    private val provider: CalendarContextProvider,
    private val onConfirm: (FinConvoContextItem?) -> Unit
) : LinearLayout(context) {
    
    private val listView: ListView
    private val confirmButton: Button
    private var events: List<CalendarContextProvider.CalendarEvent> = emptyList()
    private var selectedIndex: Int? = null
    
    init {
        orientation = LinearLayout.VERTICAL
        setPadding(16, 16, 16, 16)
        
        // Title
        val title = TextView(context).apply {
            text = "Select Calendar Event"
            textSize = 20f
            setPadding(0, 0, 0, 16)
            gravity = Gravity.CENTER
        }
        addView(title)
        
        // ListView
        listView = ListView(context).apply {
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                0,
                1.0f
            )
        }
        addView(listView)
        
        // Confirm button
        confirmButton = Button(context).apply {
            text = "Use This Event"
            isEnabled = false
            setPadding(0, 16, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 16, 0, 0)
            }
            setOnClickListener {
                selectedIndex?.let { idx ->
                    val item = provider.createCalendarItem(events[idx])
                    onConfirm(item)
                } ?: run {
                    onConfirm(null)
                }
            }
        }
        addView(confirmButton)
        
        // Load events
        loadEvents()
    }
    
    private fun loadEvents() {
        events = provider.loadUpcomingEvents()
        
        if (events.isEmpty()) {
            showEmptyState()
        } else {
            listView.adapter = EventAdapter()
            listView.setOnItemClickListener { _, _, position, _ ->
                selectedIndex = position
                (listView.adapter as EventAdapter).notifyDataSetChanged()
                confirmButton.isEnabled = true
            }
        }
    }
    
    private fun showEmptyState() {
        val emptyView = TextView(context).apply {
            text = "📅\n\nNo upcoming events\nin the next 30 days"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.GRAY)
            setPadding(32, 64, 32, 64)
        }
        listView.emptyView = emptyView
    }
    
    private inner class EventAdapter : BaseAdapter() {
        override fun getCount(): Int = events.size
        
        override fun getItem(position: Int): Any = events[position]
        
        override fun getItemId(position: Int): Long = position.toLong()
        
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View {
            val view = convertView ?: createEventView()
            bindEventView(view as LinearLayout, events[position], position)
            return view
        }
        
        private fun createEventView(): LinearLayout {
            return LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(16, 16, 16, 16)
                
                val title = TextView(context).apply {
                    id = generateViewId()
                    textSize = 16f
                    setTextColor(Color.BLACK)
                    setTypeface(null, android.graphics.Typeface.BOLD)
                }
                addView(title)
                
                val time = TextView(context).apply {
                    id = generateViewId()
                    textSize = 14f
                    setTextColor(Color.GRAY)
                    setPadding(0, 4, 0, 0)
                }
                addView(time)
                
                val checkmark = ImageView(context).apply {
                    id = generateViewId()
                    setImageResource(android.R.drawable.checkbox_on_background)
                    visibility = View.GONE
                    layoutParams = LinearLayout.LayoutParams(
                        48, 48
                    ).apply {
                        gravity = Gravity.END
                    }
                }
                addView(checkmark)
            }
        }
        
        private fun bindEventView(view: LinearLayout, event: CalendarContextProvider.CalendarEvent, position: Int) {
            val title = view.getChildAt(0) as TextView
            val time = view.getChildAt(1) as TextView
            val checkmark = view.getChildAt(2) as ImageView
            
            title.text = event.title
            time.text = event.summaryText()
            checkmark.visibility = if (selectedIndex == position) View.VISIBLE else View.GONE
        }
    }
}

// Detail View (matches iOS CalendarEventDetailView)
class CalendarEventDetailView(
    private val context: Context,
    private val event: CalendarContextProvider.CalendarEvent?,
    private val onDismiss: () -> Unit
) : LinearLayout(context) {
    
    init {
        orientation = LinearLayout.VERTICAL
        setPadding(20, 20, 20, 20)
        
        val title = TextView(context).apply {
            text = event?.title ?: "(No Title)"
            textSize = 24f
            setPadding(0, 0, 0, 16)
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        addView(title)
        
        val time = TextView(context).apply {
            text = event?.summaryText() ?: ""
            textSize = 16f
            setPadding(0, 0, 0, 12)
        }
        addView(time)
        
        event?.location?.let {
            if (it.isNotEmpty()) {
                val location = TextView(context).apply {
                    text = "Location: $it"
                    textSize = 16f
                    setPadding(0, 0, 0, 12)
                }
                addView(location)
            }
        }
        
        event?.notes?.let {
            if (it.isNotEmpty()) {
                val notes = TextView(context).apply {
                    text = "Notes:\n$it"
                    textSize = 16f
                    setPadding(0, 0, 0, 24)
                }
                addView(notes)
            }
        }
        
        val closeButton = Button(context).apply {
            text = "Close"
            setOnClickListener { onDismiss() }
            layoutParams = LinearLayout.LayoutParams(
                LayoutParams.WRAP_CONTENT,
                LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
            }
        }
        addView(closeButton)
    }
}
