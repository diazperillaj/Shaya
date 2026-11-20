package com.mobile.shaya.features.users.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mobile.shaya.core.crud.CrudScreen
import com.mobile.shaya.core.crud.CrudViewModel
import com.mobile.shaya.core.crud.FieldSpec
import com.mobile.shaya.core.crud.FieldType
import com.mobile.shaya.core.crud.SelectOption
import com.mobile.shaya.core.designsystem.components.ListCard
import com.mobile.shaya.core.designsystem.components.StatusChip
import com.mobile.shaya.core.designsystem.components.Tone
import com.mobile.shaya.core.di.appViewModel
import com.mobile.shaya.core.model.PersonFields
import com.mobile.shaya.core.session.Roles
import com.mobile.shaya.features.users.data.dto.UserDto

private val StaffRoles = listOf(SelectOption(Roles.USER, "Usuario"), SelectOption(Roles.ADMIN, "Administrador"))

fun roleLabel(role: String?) = when (role) {
    Roles.ADMIN -> "Administrador"
    Roles.USER -> "Usuario"
    Roles.FARMER -> "Caficultor"
    else -> "Sin rol"
}

/** ≈ `users/models/fields.ts`. La contraseña es obligatoria al crear y opcional al editar. */
private fun userFields(editing: Boolean) = listOf(
    PersonFields.name,
    PersonFields.document,
    FieldSpec("username", "Usuario", required = true, minLength = 4),
    FieldSpec(
        "password", if (editing) "Nueva contraseña" else "Contraseña", FieldType.Password,
        requiredOnCreate = true, minLength = 6,
        hint = if (editing) "Déjela vacía para no cambiarla" else null,
    ),
    PersonFields.email,
    PersonFields.phone,
    FieldSpec("role", "Rol", FieldType.Select, StaffRoles, required = true),
    PersonFields.observation,
)

/**
 * ≈ `UsersPage.tsx`: el personal consulta, el administrador crea y edita.
 * Las cuentas de caficultores se administran en Cultivo (web).
 */
@Composable
fun UsersScreen(isAdmin: Boolean) {
    val vm = appViewModel {
        CrudViewModel(
            repository = it.usersRepository,
            fields = userFields(editing = false),
            searchText = { u: UserDto -> "${u.username} ${u.person.fullName} ${u.person.document.orEmpty()}" },
            defaults = mapOf("role" to Roles.USER),
        )
    }
    var roleFilter by rememberSaveable { mutableStateOf<String?>(null) }

    CrudScreen(
        title = "Usuarios",
        entityName = "usuario",
        vm = vm,
        fields = userFields(editing = false),
        fieldsFor = ::userFields,
        canWrite = isAdmin,
        itemKey = { it.id },
        searchPlaceholder = "Buscar por usuario o nombre",
        emptyText = "No hay usuarios",
        filters = {
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(null to "Todos", Roles.ADMIN to "Administradores", Roles.USER to "Usuarios", Roles.FARMER to "Caficultores")
                    .forEach { (role, label) ->
                        FilterChip(
                            selected = roleFilter == role,
                            onClick = {
                                roleFilter = role
                                vm.setFilter { u: UserDto -> role == null || u.role == role }
                            },
                            label = { Text(label) },
                        )
                    }
            }
        },
    ) { user, onEdit ->
        ListCard(
            title = user.person.fullName,
            subtitle = "@${user.username}",
            lines = listOfNotNull(user.person.email, user.person.document?.let { "Doc. $it" }),
            // Las cuentas de caficultor no se editan aquí
            onClick = onEdit.takeIf { user.role != Roles.FARMER },
        ) {
            StatusChip(
                roleLabel(user.role),
                when (user.role) {
                    Roles.ADMIN -> Tone.Success
                    Roles.FARMER -> Tone.Warning
                    else -> Tone.Neutral
                },
            )
        }
    }
}
