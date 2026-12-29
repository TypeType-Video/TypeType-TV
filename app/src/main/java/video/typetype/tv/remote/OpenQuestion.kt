package video.typetype.tv.remote

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import video.typetype.tv.data.session.SessionManager
import video.typetype.tv.data.session.SessionState

// "Who's watching" left without an answer. Closed, the TV answers for its last account, as after a restart, and the
// question comes back with the app. Not when a video opens it: whoever sent it gets it.
class OpenQuestion(private val session: SessionManager, private val scope: CoroutineScope) {
    private var standIn: Job? = null

    fun leave() {
        val question = session.state.value as? SessionState.Choosing ?: return
        if (question.previous == null) standIn = scope.launch { session.restore(ask = false) }
    }

    fun comeBack(called: Boolean) {
        val answering = standIn
        standIn = null
        when {
            called -> session.cancelAccountChoice()
            answering != null -> scope.launch {
                answering.cancelAndJoin()
                session.askAgain()
            }
        }
    }
}
