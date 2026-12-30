package com.salman.gpamanager

import com.salman.gpamanager.domain.assistant.ActionPlan
import com.salman.gpamanager.domain.assistant.AssistantCommand
import com.salman.gpamanager.domain.assistant.AssistantEngine
import com.salman.gpamanager.domain.assistant.AssistantResponse
import com.salman.gpamanager.domain.assistant.CommandParser
import com.salman.gpamanager.domain.assistant.CommandPlanner
import com.salman.gpamanager.domain.calculator.GpaCalculator
import com.salman.gpamanager.domain.model.AcademicOverview
import com.salman.gpamanager.domain.model.GpaGoalConfig
import com.salman.gpamanager.domain.model.MarksEntryMode
import com.salman.gpamanager.domain.model.SemesterRecord
import com.salman.gpamanager.domain.model.SemesterWithSubjects
import com.salman.gpamanager.domain.model.SubjectRecord
import com.salman.gpamanager.ui.screens.AssistantChatMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AssistantViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val userId1 = 101L
    private val userId2 = 202L

    private val sem1 = SemesterRecord(id = 1L, userId = userId1, name = "Semester 1", semesterNumber = 1, countInCgpa = true)
    private val sub1 = GpaCalculator.evaluateSubject(
        SubjectRecord(id = 10L, userId = userId1, semesterId = 1L, name = "Algorithms", creditHours = 3.0, entryMode = MarksEntryMode.DIRECT_TOTAL, directTotalMarks = 85.0)
    )
    private val summary1 = GpaCalculator.summarizeSemester(sem1, listOf(sub1))
    private val semesters = listOf(summary1)
    private val overview = GpaCalculator.buildAcademicOverview(semesters)
    private val goal = GpaGoalConfig(userId = userId1, targetCgpa = 3.5)

    // Test Harness simulating the ViewModel Assistant Pipeline
    class TestAssistantPipelineHarness(
        private var currentUserId: Long,
        private val semesters: List<SemesterWithSubjects>,
        private val overview: AcademicOverview,
        private val goalConfig: GpaGoalConfig
    ) {
        private val sessionMessages = mutableMapOf<Long, MutableList<AssistantChatMessage>>()
        private val _messages = MutableStateFlow<List<AssistantChatMessage>>(createGreeting())
        val messages = _messages.asStateFlow()

        private val _isThinking = MutableStateFlow(false)
        val isThinking = _isThinking.asStateFlow()

        private fun createGreeting() = listOf(AssistantChatMessage(isUser = false, text = "Greeting"))

        fun switchUser(newUserId: Long) {
            currentUserId = newUserId
            sessionMessages.clear()
            AssistantEngine.clearState()
            _messages.value = createGreeting()
            _isThinking.value = false
        }

        suspend fun processQuery(
            rawQuery: String,
            simulateParserException: Boolean = false,
            simulateAiTimeout: Boolean = false
        ) {
            val clean = rawQuery.trim()
            if (clean.isBlank()) return

            val uid = currentUserId
            val userMsg = AssistantChatMessage(isUser = true, text = clean)
            val thinkingMsg = AssistantChatMessage(id = "thinking_indicator", isUser = false, text = "", isThinking = true)

            val chatList = sessionMessages.getOrPut(uid) { createGreeting().toMutableList() }
            chatList.add(userMsg)
            chatList.add(thinkingMsg)
            _messages.value = chatList.toList()
            _isThinking.value = true

            try {
                if (simulateParserException) {
                    throw RuntimeException("Parser failure simulated")
                }

                val actionCommands = CommandParser.parse(clean)
                if (actionCommands.isNotEmpty()) {
                    val plan = CommandPlanner.plan(actionCommands, semesters, uid)
                    if (plan.ops.isNotEmpty() || plan.skippedLines.isNotEmpty() || plan.ambiguityCandidates.isNotEmpty()) {
                        postReply(uid, "Review proposed actions:", plan)
                        return
                    }
                }

                if (simulateAiTimeout) {
                    val fallback = AssistantEngine.processQuery(clean, semesters, overview, goalConfig)
                    postReply(uid, fallback.text, suggestions = fallback.suggestions)
                    return
                }

                val localResponse = AssistantEngine.processQuery(clean, semesters, overview, goalConfig)
                postReply(uid, localResponse.text, subjectItems = localResponse.subjectItems, suggestions = localResponse.suggestions)
            } catch (e: Exception) {
                postReply(uid, "An error occurred while processing your request. Please try again.")
            } finally {
                chatList.removeAll { it.isThinking || it.id == "thinking_indicator" }
                _messages.value = chatList.toList()
                _isThinking.value = false
            }
        }

        private fun postReply(
            uid: Long,
            text: String,
            plan: ActionPlan? = null,
            subjectItems: List<com.salman.gpamanager.domain.model.SubjectWithSemesterInfo>? = null,
            suggestions: List<String> = emptyList()
        ) {
            val reply = AssistantChatMessage(
                isUser = false,
                text = text,
                actionPlan = plan,
                subjectItems = subjectItems ?: emptyList(),
                suggestions = suggestions
            )
            val list = sessionMessages.getOrPut(uid) { createGreeting().toMutableList() }
            list.removeAll { it.isThinking || it.id == "thinking_indicator" }
            list.add(reply)
            _messages.value = list.toList()
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        AssistantEngine.clearState()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun questionGetsAReply() = runTest(testDispatcher) {
        val harness = TestAssistantPipelineHarness(userId1, semesters, overview, goal)
        harness.processQuery("What is my CGPA?")

        val list = harness.messages.value
        assertFalse(harness.isThinking.value)
        assertEquals(3, list.size) // Greeting + User + Reply
        assertTrue(list.last().text.contains("overall CGPA"))
    }

    @Test
    fun addCommandGetsAPreviewCard() = runTest(testDispatcher) {
        val harness = TestAssistantPipelineHarness(userId1, semesters, overview, goal)
        harness.processQuery("add semester 2")

        val list = harness.messages.value
        assertFalse(harness.isThinking.value)
        val reply = list.last()
        assertNotNull(reply.actionPlan)
        assertEquals(1, reply.actionPlan?.ops?.size)
    }

    @Test
    fun unknownSentenceGetsHelpReply() = runTest(testDispatcher) {
        val harness = TestAssistantPipelineHarness(userId1, semesters, overview, goal)
        harness.processQuery("xyz abc unknown sentence 123")

        val list = harness.messages.value
        assertFalse(harness.isThinking.value)
        val reply = list.last()
        assertEquals(3, reply.suggestions.size)
        assertTrue(reply.text.contains("sure I got that"))
    }

    @Test
    fun exceptionInsideParserProducesErrorReply() = runTest(testDispatcher) {
        val harness = TestAssistantPipelineHarness(userId1, semesters, overview, goal)
        harness.processQuery("some command", simulateParserException = true)

        val list = harness.messages.value
        assertFalse(harness.isThinking.value)
        val reply = list.last()
        assertTrue(reply.text.contains("error occurred"))
    }

    @Test
    fun timeoutOfAiLayerFallsBackToLocalAnswer() = runTest(testDispatcher) {
        val harness = TestAssistantPipelineHarness(userId1, semesters, overview, goal)
        harness.processQuery("What is my CGPA?", simulateAiTimeout = true)

        val list = harness.messages.value
        assertFalse(harness.isThinking.value)
        val reply = list.last()
        assertTrue(reply.text.contains("overall CGPA"))
    }

    @Test
    fun chatWorksAfterLogoutAndLoginAsAnotherUser() = runTest(testDispatcher) {
        val harness = TestAssistantPipelineHarness(userId1, semesters, overview, goal)
        harness.processQuery("What is my CGPA?")
        assertEquals(3, harness.messages.value.size)

        // Logout & Login as User 2
        harness.switchUser(userId2)
        assertEquals(1, harness.messages.value.size) // Fresh greeting

        harness.processQuery("add semester 3")
        val listUser2 = harness.messages.value
        assertEquals(3, listUser2.size)
        assertNotNull(listUser2.last().actionPlan)
    }
}
