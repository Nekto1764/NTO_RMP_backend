package ru.nto.team

import java.time.Clock
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object RequestValidation {
    private val fmt: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss")
    private val phoneRegex = Regex("^\\+7\\d{10}$")

    fun validateCreate(body: CreateRequestBody, clock: Clock, msk: ZoneId): ValidatedCreate {
        val errors = LinkedHashMap<String, String>()

        val fullName = body.fullName?.trim().orEmpty()
        if (fullName.length !in 5..150) {
            errors["fullName"] = "Full name must be 5..150 characters"
        }

        val phone = body.phone?.trim().orEmpty()
        if (!phoneRegex.matches(phone)) {
            errors["phone"] = "Phone must be +7 followed by 10 digits"
        }

        val organization = body.organization?.trim()?.takeIf { it.isNotEmpty() }
        if (organization != null && organization.length > 150) {
            errors["organization"] = "Organization must be at most 150 characters"
        }

        val purpose = body.purpose?.trim().orEmpty()
        if (purpose.length !in 5..200) {
            errors["purpose"] = "Purpose must be 5..200 characters"
        }

        var vf: LocalDateTime? = null
        var vt: LocalDateTime? = null
        try {
            vf = LocalDateTime.parse(body.validFrom?.trim().orEmpty(), fmt)
        } catch (_: DateTimeParseException) {
            errors["validFrom"] = "Invalid date format"
        }
        try {
            vt = LocalDateTime.parse(body.validTo?.trim().orEmpty(), fmt)
        } catch (_: DateTimeParseException) {
            errors["validTo"] = "Invalid date format"
        }

        if (vf != null && vf.atZone(msk).toInstant().isBefore(clock.instant())) {
            errors["validFrom"] = "validFrom must not be in the past"
        }

        if (vf != null && vt != null) {
            if (!vt.isAfter(vf)) {
                errors["validTo"] = "validTo must be after validFrom"
            } else if (vt.toLocalDate() != vf.toLocalDate()) {
                errors["validTo"] = "validTo must be on the same calendar day as validFrom"
            }
        }

        if (errors.isNotEmpty()) throw FieldErrorsException(errors)

        return ValidatedCreate(
            fullName = fullName,
            phone = phone,
            organization = organization,
            purpose = purpose,
            validFrom = vf!!,
            validTo = vt!!,
        )
    }

    fun validateDecision(body: DecisionBody): ValidatedDecision {
        val errors = LinkedHashMap<String, String>()

        val statusRaw = body.status?.trim().orEmpty()
        val target: RequestStatus? = when (statusRaw) {
            "APPROVED" -> RequestStatus.APPROVED
            "REJECTED" -> RequestStatus.REJECTED
            else -> {
                errors["status"] = "Status must be APPROVED or REJECTED"
                null
            }
        }

        val commentRaw = body.comment?.trim()
        var comment: String? = null
        when (target) {
            RequestStatus.REJECTED -> {
                if (commentRaw.isNullOrEmpty() || commentRaw.length > 500) {
                    errors["comment"] = "Comment must be 1..500 characters"
                } else {
                    comment = commentRaw
                }
            }
            RequestStatus.APPROVED -> comment = null
            RequestStatus.PENDING, RequestStatus.CANCELLED -> Unit
            null -> Unit
        }

        if (errors.isNotEmpty()) throw FieldErrorsException(errors)

        return ValidatedDecision(target!!, comment)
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