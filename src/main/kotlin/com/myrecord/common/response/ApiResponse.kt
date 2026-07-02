package com.myrecord.common.response

data class ApiResponse<T>(
    val success: Boolean,
    val message: String? = null,
    val data: T? = null
) {
    companion object {
        fun <T> ok(data: T? = null, message: String? = null) =
            ApiResponse(success = true, message = message, data = data)

        fun error(message: String) =
            ApiResponse<Nothing>(success = false, message = message)
    }
}
