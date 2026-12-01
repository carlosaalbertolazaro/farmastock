package com.example.appcrud.features.staff.data

import com.example.appcrud.core.network.apiCall
import com.example.appcrud.features.auth.domain.model.UserRole
import com.example.appcrud.features.staff.domain.model.StaffMember
import com.example.appcrud.features.staff.domain.repository.StaffRepository
import javax.inject.Inject

class StaffRepositoryImpl @Inject constructor(
    private val api: StaffApi,
) : StaffRepository {
    override suspend fun createMember(
        name: String,
        email: String,
        temporaryPassword: String,
        role: UserRole,
    ): Result<StaffMember> = apiCall {
        api.createUser(
            CreateStaffRequestDto(
                name = name,
                email = email,
                password = temporaryPassword,
                role = role.apiValue,
            ),
        )
    }.map { response ->
        StaffMember(
            id = response.id,
            name = response.name,
            email = response.email,
            role = UserRole.fromApi(response.role),
        )
    }
}
