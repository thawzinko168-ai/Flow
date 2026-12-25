package io.github.aedev.flow.data.customfeatures

import android.content.Context
import com.google.common.truth.Truth.assertThat
import io.github.aedev.flow.R
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DictionaryViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private val api = mockk<NvidiaApi>()
    private val store = mockk<CustomFeaturesStore>()
    private val context = mockk<Context>()

    private val noKeyMessage = "Add your NVIDIA key"
    private val errorMessage = "Couldn't look that up"

    private lateinit var viewModel: DictionaryViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        every { context.getString(R.string.dictionary_no_key) } returns noKeyMessage
        every { context.getString(R.string.dictionary_error) } returns errorMessage
        every { store.apiKey } returns flowOf("test-key")
        every { store.selectedModel } returns flowOf("test-model")
        viewModel = DictionaryViewModel(context, api, store)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun definition(word: String): WordDefinition =
        WordDefinition(
            word = word,
            frequency = "common",
            partOfSpeech = "verb",
            wordMeaning = "$word meaning",
            sentenceMeaning = "$word sentence",
        )

    @Test
    fun `a successful lookup shows the definition with nothing to go back to`() =
        runTest {
            coEvery { api.defineWord("run", "I run fast.", "test-model", "test-key") } returns
                DefinitionResult.Success(definition("run"))

            viewModel.onWordTapped(WordTap("run", "I run fast."))
            testDispatcher.scheduler.advanceUntilIdle()

            val state = viewModel.state.value
            assertThat(state.visible).isTrue()
            assertThat(state.isLoading).isFalse()
            assertThat(state.current?.word).isEqualTo("run")
            assertThat(state.currentSentence).isEqualTo("I run fast.")
            assertThat(state.canGoBack).isFalse()
            assertThat(state.error).isNull()
        }

    @Test
    fun `a word wrapped in punctuation is looked up bare`() =
        runTest {
            coEvery { api.defineWord(any(), any(), any(), any()) } returns
                DefinitionResult.Success(definition("run"))

            viewModel.onWordTapped(WordTap("run.", "I run fast."))
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify { api.defineWord("run", "I run fast.", "test-model", "test-key") }
        }

    @Test
    fun `a tap that is only punctuation is ignored`() =
        runTest {
            viewModel.onWordTapped(WordTap("...", "wait..."))
            testDispatcher.scheduler.advanceUntilIdle()

            coVerify(exactly = 0) { api.defineWord(any(), any(), any(), any()) }
            assertThat(viewModel.state.value.visible).isFalse()
        }

    @Test
    fun `a second lookup enables going back to the first`() =
        runTest {
            coEvery { api.defineWord("run", any(), any(), any()) } returns
                DefinitionResult.Success(definition("run"))
            coEvery { api.defineWord("fast", any(), any(), any()) } returns
                DefinitionResult.Success(definition("fast"))

            viewModel.onWordTapped(WordTap("run", "I run fast."))
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onWordTapped(WordTap("fast", "I run fast."))
            testDispatcher.scheduler.advanceUntilIdle()

            val chained = viewModel.state.value
            assertThat(chained.current?.word).isEqualTo("fast")
            assertThat(chained.canGoBack).isTrue()

            viewModel.goBack()

            val popped = viewModel.state.value
            assertThat(popped.current?.word).isEqualTo("run")
            assertThat(popped.canGoBack).isFalse()
        }

    @Test
    fun `dismiss clears the popup`() =
        runTest {
            coEvery { api.defineWord(any(), any(), any(), any()) } returns
                DefinitionResult.Success(definition("run"))

            viewModel.onWordTapped(WordTap("run", "I run fast."))
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.dismiss()

            val state = viewModel.state.value
            assertThat(state.visible).isFalse()
            assertThat(state.current).isNull()
        }

    @Test
    fun `a blank key surfaces the no-key message and skips the lookup`() =
        runTest {
            every { store.apiKey } returns flowOf("")

            viewModel.onWordTapped(WordTap("run", "I run fast."))
            testDispatcher.scheduler.advanceUntilIdle()

            assertThat(viewModel.state.value.error).isEqualTo(noKeyMessage)
            assertThat(viewModel.state.value.isLoading).isFalse()
            coVerify(exactly = 0) { api.defineWord(any(), any(), any(), any()) }
        }

    @Test
    fun `an API error surfaces the generic error`() =
        runTest {
            coEvery { api.defineWord(any(), any(), any(), any()) } returns
                DefinitionResult.Unauthorized("bad key")

            viewModel.onWordTapped(WordTap("run", "I run fast."))
            testDispatcher.scheduler.advanceUntilIdle()

            assertThat(viewModel.state.value.error).isEqualTo(errorMessage)
            assertThat(viewModel.state.value.current).isNull()
        }
}
