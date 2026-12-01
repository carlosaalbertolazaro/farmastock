package com.example.appcrud.features.staff

import com.example.appcrud.features.auth.domain.model.UserRole
import com.example.appcrud.features.staff.domain.model.StaffMember
import com.example.appcrud.features.staff.domain.repository.StaffRepository
import com.example.appcrud.features.staff.domain.usecase.CreateStaffMemberUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CreateStaffMemberUseCaseTest {
    private val repository = FakeStaffRepository()
    private val useCase = CreateStaffMemberUseCase(repository)

    @Test
    fun `admin crea operador sin seed y se conservan rol y datos`() = runTest {
        val result = useCase("María Trabajadora", "maria@farmastock.local", "Temporal123*", UserRole.OPERADOR)

        assertTrue(result.isSuccess)
        assertEquals(UserRole.OPERADOR, repository.savedRole)
        assertEquals("maria@farmastock.local", repository.savedEmail)
    }

    @Test
    fun `rechaza correo invalido y contrasena corta antes de API`() = runTest {
        assertTrue(useCase("María", "no-es-correo", "Temporal123*", UserRole.ADMIN).isFailure)
        assertTrue(useCase("María", "maria@farmastock.local", "123", UserRole.ADMIN).isFailure)
        assertEquals(0, repository.calls)
    }

    private class FakeStaffRepository : StaffRepository {
        var calls = 0
        var savedRole: UserRole? = null
        var savedEmail: String? = null

        override suspend fun createMember(
            name: String,
            email: String,
            temporaryPassword: String,
            role: UserRole,
        ): Result<StaffMember> {
            calls++
            savedRole = role
            savedEmail = email
            return Result.success(StaffMember("staff-1", name, email, role))
        }
    }
}
