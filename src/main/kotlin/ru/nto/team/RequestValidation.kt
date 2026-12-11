package ru.nto.team

import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle

object RequestValidation {
    private val formatter = DateTimeFormatter
        .ofPattern("uuuu-MM-dd'T'HH:mm:ss")
        .withResolverStyle(ResolverStyle.STRICT)
    private val phonePattern = Regex("\\+7[0-9]{10}")
    private val datePattern = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}T[0-9]{2}:[0-9]{2}:[0-9]{2}")

    private fun normalized(value: String?): String? = value?.trim()

    private fun length(value: String): Int = value.codePointCount(0, value.length)

    private fun parseDate(value: String?): LocalDateTime? {
        val normalizedValue = normalized(value) ?: return null
        if (!datePattern.matches(normalizedValue)) return null
        return try {
            LocalDateTime.parse(normalizedValue, formatter)
        } catch (_: DateTimeParseException) {
            null
        }
    }

    fun validateCreate(body: CreateRequestBody, clock: Clock, msk: ZoneId): ValidatedCreate {
        val errors = linkedMapOf<String, String>()

        val fullName = normalized(body.fullName).orEmpty()
        if (length(fullName) !in 5..150) {
            errors["fullName"] = "Full name must be 5..150 characters"
        }

        val phone = normalized(body.phone).orEmpty()
        if (!phonePattern.matches(phone)) {
            errors["phone"] = "Phone must be +7 followed by 10 digits"
        }

        val organization = normalized(body.organization)?.takeIf { it.isNotEmpty() }
        if (organization != null && length(organization) > 150) {
            errors["organization"] = "Organization must be at most 150 characters"
        }

        val purpose = normalized(body.purpose).orEmpty()
        if (length(purpose) !in 5..200) {
            errors["purpose"] = "Purpose must be 5..200 characters"
        }

        val validFrom = parseDate(body.validFrom)
        if (validFrom == null) {
            errors["validFrom"] = "Invalid date format"
        }

        val validTo = parseDate(body.validTo)
        if (validTo == null) {
            errors["validTo"] = "Invalid date format"
        }

        val now = LocalDateTime.ofInstant(clock.instant(), msk)
        if (validFrom != null && validFrom.isBefore(now)) {
            errors["validFrom"] = "validFrom must not be in the past"
        }

        if (validFrom != null && validTo != null) {
            if (!validTo.isAfter(validFrom)) {
                errors["validTo"] = "validTo must be after validFrom"
            }
            if (validTo.toLocalDate() != validFrom.toLocalDate()) {
                errors["validTo"] = "validTo must be on the same calendar day as validFrom"
            }
        }

        if (errors.isNotEmpty()) throw FieldErrorsException(errors)

        return ValidatedCreate(
            fullName = fullName,
            phone = phone,
            organization = organization,
            purpose = purpose,
            validFrom = requireNotNull(validFrom),
            validTo = requireNotNull(validTo),
        )
    }

    fun validateDecision(body: DecisionBody): ValidatedDecision {
        val errors = linkedMapOf<String, String>()
        val status = when (normalized(body.status)) {
            "APPROVED" -> RequestStatus.APPROVED
            "REJECTED" -> RequestStatus.REJECTED
            else -> {
                errors["status"] = "Status must be APPROVED or REJECTED"
                null
            }
        }

        val rawComment = normalized(body.comment)
        val comment = when (status) {
            RequestStatus.REJECTED -> {
                if (rawComment.isNullOrEmpty() || length(rawComment) !in 1..500) {
                    errors["comment"] = "Comment must be 1..500 characters"
                    null
                } else {
                    rawComment
                }
            }
            RequestStatus.APPROVED -> null
            else -> null
        }

        if (errors.isNotEmpty()) throw FieldErrorsException(errors)
        return ValidatedDecision(requireNotNull(status), comment)
    }
}

data class ValidatedCreate(
    val fullName: String,
    val phone: String,
    val organization: String?,
    val purpose: String,
    val validFrom: LocalDateTime,
    val validTo: LocalDateTime,
)

data class ValidatedDecision(
    val status: RequestStatus,
    val comment: String?,
)
