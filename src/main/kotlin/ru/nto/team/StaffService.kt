package ru.nto.team

import org.springframework.stereotype.Service

@Service
class StaffService(private val repository: StaffRepository) {

    fun findStaff(code: String) : Staff{
        if(code.length != 4){
            throw ApiException(400, "Invalid code format")
        }
        for(symbol in code){
            if(symbol !in 'A'..'Z' && symbol !in 'a'..'z' && symbol !in '0'..'9'){
                throw ApiException(400, "Invalid code format")
            }
        }
        val staff = repository.findByCode(code)
        if(staff == null){
            throw ApiException(401, "Unauthorized")
        }
        return staff
    }
    fun profile(code: String): ProfileDto{
        val staff = findStaff(code)
        return ProfileDto(staff.fullName)
    }
}
