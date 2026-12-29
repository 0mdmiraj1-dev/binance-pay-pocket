package com.tradershohan.pocketpay

enum class Operation { SIGN_IN, SIGN_UP, SIGN_OUT, SAVE_KEYS, IMPORT_KEYS, REMOVE_KEYS, BALANCE, REFRESH, PAY, RECEIVE, ORDER, DELETE, EXPORT, UPDATE_CHECK, UPDATE_DOWNLOAD }
enum class FeedbackKind { SUCCESS, INFO, ERROR, WARNING }
data class Feedback(val id: Long, val kind: FeedbackKind, val text: String)
object UiState {
    fun paymentKind(status: String): FeedbackKind = when(status) {
        "PAID" -> FeedbackKind.SUCCESS
        "FAILED", "CANCELED", "CANCELLED", "EXPIRED" -> FeedbackKind.ERROR
        else -> FeedbackKind.INFO
    }
    fun consume(events: List<Feedback>, id: Long): List<Feedback> = events.filterNot { it.id == id }
    fun loading(active: Operation?, target: Operation): Boolean = active == target
}
