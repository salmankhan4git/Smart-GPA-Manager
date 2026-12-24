package com.salman.gpamanager

import com.salman.gpamanager.domain.assistant.AssistantEngine
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.ui.screens.AssistantChatMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AssistantSessionIsolationTest {

    private val sem1UserA = SemesterRecord(id = 1L, userId = 101L, name = "Semester 1", semesterNumber = 1, countInCgpa = true)
    private val subA = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 1L, userId = 101L, semesterId = 1L, name = "Algorithms", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0)
    )
    private val summaryUserA = GpaCalculator.summarizeSemester(sem1UserA, listOf(subA))
    private val summariesUserA = listOf(summaryUserA)
    private val overviewUserA = GpaCalculator.buildAcademicOverview(summariesUserA)
    private val goalUserA = GpaGoalConfig(userId = 101L, targetCgpa = 3.8)

    private val sem1UserB = SemesterRecord(id = 2L, userId = 202L, name = "Semester 1", semesterNumber = 1, countInCgpa = true)
    private val subB1 = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 2L, userId = 202L, semesterId = 2L, name = "Physics", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 40.0)
    )
    private val summaryUserB1 = GpaCalculator.summarizeSemester(sem1UserB, listOf(subB1))

    private val sem2UserB = SemesterRecord(id = 3L, userId = 202L, name = "Semester 2", semesterNumber = 2, countInCgpa = true)
    private val subB2 = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 3L, userId = 202L, semesterId = 3L, name = "Databases", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 90.0)
    )
    private val summaryUserB2 = GpaCalculator.summarizeSemester(sem2UserB, listOf(subB2))

    private val summariesUserB = listOf(summaryUserB1, summaryUserB2)
    private val overviewUserB = GpaCalculator.buildAcademicOverview(summariesUserB)
    private val goalUserB = GpaGoalConfig(userId = 202L, targetCgpa = 3.2)

    class TestAssistantSessionTracker {
        private var currentUserId: Long? = null
        private val sessionMessagesMap = mutableMapOf<Long, MutableList<AssistantChatMessage>>()

        private fun createInitialGreeting(): List<AssistantChatMessage> {
            return listOf(
                AssistantChatMessage(
                    isUser = false,
                    text = "Hello! I am your Academic Assistant. Ask me anything about your marks, GPA, or subjects in English or Roman Urdu."
                )
            )
        }

        fun switchSession(newUserId: Long?) {
            currentUserId = newUserId
            sessionMessagesMap.clear()
            AssistantEngine.clearState()
        }

        fun getActiveMessages(): List<AssistantChatMessage> {
            val uid = currentUserId ?: return createInitialGreeting()
            return sessionMessagesMap[uid]?.toList() ?: createInitialGreeting()
        }

        fun sendUserQuery(
            query: String,
            semesters: List<com.salman.gpamanager.domain.model.SemesterWithSubjects>,
            overview: com.salman.gpamanager.domain.model.AcademicOverview,
            goal: com.salman.gpamanager.domain.model.GpaGoalConfig
        ) {
            val uid = currentUserId ?: return
            val userMsg = AssistantChatMessage(isUser = true, text = query)
            val chatList = sessionMessagesMap.getOrPut(uid) { createInitialGreeting().toMutableList() }
            chatList.add(userMsg)

            val res = AssistantEngine.processQuery(query, semesters, overview, goal)
            val assistantMsg = AssistantChatMessage(
                isUser = false,
                text = res.text,
                subjectItems = res.subjectItems,
                suggestions = res.suggestions
            )
            chatList.add(assistantMsg)
        }
    }

    @Before
    fun setUp() {
        AssistantEngine.clearState()
    }

    @Test
    fun userAChats_logout_userBSeesEmptyChat() {
        val tracker = TestAssistantSessionTracker()

        // User A logs in
        tracker.switchSession(101L)
        tracker.sendUserQuery("semester 1 ka gpa?", summariesUserA, overviewUserA, goalUserA)

        // Verify User A has chat history
        val userAMessages = tracker.getActiveMessages()
        assertEquals(3, userAMessages.size) // Initial greeting + user query + assistant response
        assertTrue(userAMessages.any { it.isUser && it.text.contains("semester 1") })

        // User A logs out
        tracker.switchSession(null)

        // User B logs in
        tracker.switchSession(202L)

        // Verify User B sees an empty chat (only initial greeting)
        val userBMessages = tracker.getActiveMessages()
        assertEquals(1, userBMessages.size)
        assertFalse(userBMessages.any { it.isUser })
        assertEquals(
            "Hello! I am your Academic Assistant. Ask me anything about your marks, GPA, or subjects in English or Roman Urdu.",
            userBMessages.first().text
        )
    }

    @Test
    fun guestChats_loginAsUser_seesEmptyChat() {
        val tracker = TestAssistantSessionTracker()

        // Guest session (guest ID = 999L)
        tracker.switchSession(999L)
        tracker.sendUserQuery("mere konse paper fail hain?", summariesUserA, overviewUserA, goalUserA)

        // Verify Guest has chat history
        val guestMessages = tracker.getActiveMessages()
        assertEquals(3, guestMessages.size)

        // Login as User A (ID = 101L)
        tracker.switchSession(101L)

        // User sees an empty chat (only initial greeting)
        val userMessages = tracker.getActiveMessages()
        assertEquals(1, userMessages.size)
        assertFalse(userMessages.any { it.isUser })
        assertEquals(
            "Hello! I am your Academic Assistant. Ask me anything about your marks, GPA, or subjects in English or Roman Urdu.",
            userMessages.first().text
        )
    }

    @Test
    fun userALogsInAgain_seesEmptyChatNotOldHistory() {
        val tracker = TestAssistantSessionTracker()

        // User A logs in & chats
        tracker.switchSession(101L)
        tracker.sendUserQuery("top 1 subjects", summariesUserA, overviewUserA, goalUserA)
        assertEquals(3, tracker.getActiveMessages().size)

        // User A logs out
        tracker.switchSession(null)
        assertEquals(1, tracker.getActiveMessages().size)

        // User A logs in again
        tracker.switchSession(101L)

        // User A sees an empty chat (not old history)
        val messages = tracker.getActiveMessages()
        assertEquals(1, messages.size)
        assertFalse(messages.any { it.isUser })
    }

    @Test
    fun assistantEngineLastTopicIsClearedOnSessionSwitch() {
        // User A asks a context-setting query
        AssistantEngine.processQuery("semester 1 ka gpa?", summariesUserA, overviewUserA, goalUserA)
        assertEquals("semester 1", AssistantEngine.getLastTopicForTesting())

        // Session switch / logout occurs
        AssistantEngine.clearState()

        // Verify last topic is cleared
        assertNull(AssistantEngine.getLastTopicForTesting())

        // Follow-up query without previous topic context does not leak previous user's topic
        val res = AssistantEngine.processQuery("aur semester 2?", summariesUserB, overviewUserB, goalUserB)
        assertTrue(res.text.contains("Semester 2"))
    }
}
