package com.uep.classhub.data

data class UserAccount(
    val name: String,
    val email: String
)

data class AuthResult(
    val success: Boolean,
    val message: String? = null
) {
    companion object {
        fun ok() = AuthResult(success = true)

        fun error(message: String) = AuthResult(success = false, message = message)
    }
}
