package ru.nto.team

import org.springframework.data.jpa.repository.JpaRepository

interface StaffRepository : JpaRepository<Staff, Long> {
    fun findByCode(code: String): Staff?
}

interface PassRequestRepository : JpaRepository<PassRequest, Long> {
    fun findByHost(host: Staff): List<PassRequest>

    fun findByHost_IdAndPhoneAndStatusIn(
        hostId: Long,
        phone: String,
        statuses: Collection<RequestStatus>,
    ): List<PassRequest>
}
