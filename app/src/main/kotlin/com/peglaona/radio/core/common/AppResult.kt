package com.peglaona.radio.core.common

sealed interface AppResult<out T> {
    data class Success<T>(val value: T) : AppResult<T>
    data class Failure(val error: AppError) : AppResult<Nothing>
}

sealed interface AppError {
    data object Offline : AppError
    data object CatalogUnavailable : AppError
    data class InvalidData(val message: String = "") : AppError
    data class PlaybackFailed(val message: String = "") : AppError
    data class StorageFailed(val message: String = "") : AppError
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(value))
    is AppResult.Failure -> this
}
