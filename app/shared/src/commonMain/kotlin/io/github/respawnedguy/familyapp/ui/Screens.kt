package io.github.respawnedguy.familyapp.ui

import io.github.respawnedguy.familyapp.domain.Choices
import io.github.respawnedguy.familyapp.resources.family_people_hint
import io.github.respawnedguy.familyapp.resources.search_contacts
import io.github.respawnedguy.familyapp.domain.contacts.ContactViews
import io.github.respawnedguy.familyapp.resources.local_only_later
import io.github.respawnedguy.familyapp.resources.local_only_setup
import io.github.respawnedguy.familyapp.resources.local_only_text
import io.github.respawnedguy.familyapp.resources.local_only_title
import org.jetbrains.compose.resources.stringResource
import io.github.respawnedguy.familyapp.resources.Res
import io.github.respawnedguy.familyapp.resources.family_concerns_count
import io.github.respawnedguy.familyapp.resources.family_open_count
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.respawnedguy.familyapp.domain.DateFormat
import io.github.respawnedguy.familyapp.domain.FamilyData
import io.github.respawnedguy.familyapp.domain.Member
import io.github.respawnedguy.familyapp.domain.MemberKind
import io.github.respawnedguy.familyapp.domain.PersonTiles
import io.github.respawnedguy.familyapp.domain.Views
import io.github.respawnedguy.familyapp.presentation.AppModel
import io.github.respawnedguy.familyapp.presentation.SettingsPage

/** Room under a list so its last row scrolls clear of the navigation bar and the capture button. */
internal val NavBarSpace = 55.dp + 34.dp

internal val ListPadding = PaddingValues(start = 13.dp, end = 13.dp, bottom = NavBarSpace)

/** P1-11: one quiet card, no notification; "Später" puts it aside for 30 more entries. */
@Composable
internal fun LocalOnlyCard(model: AppModel) {
    val c = LocalFamilyColors.current
    Column(
        Modifier.fillMaxWidth().padding(top = 13.dp).clip(RoundedCornerShape(Radius.Card))
            .background(c.card).padding(13.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            stringResource(Res.string.local_only_title), Modifier.semantics { heading() },
            fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = c.text,
        )
        Text(
            stringResource(Res.string.local_only_text),
            fontSize = 14.sp, color = c.textSecondary,
        )
        val setup: @Composable () -> Unit = {
            OutlinedButton(onClick = { model.openSettings(SettingsPage.BACKUP); model.chooseBackupFolder() }) {
                Text(stringResource(Res.string.local_only_setup))
            }
        }
        val later: @Composable () -> Unit = {
            TextButton(onClick = { model.dismissLocalOnlyHint() }) { Text(stringResource(Res.string.local_only_later)) }
        }
        // At large font sizes the two buttons do not fit side by side on narrow phones.
        if (largeFont()) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { setup(); later() }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { setup(); later() }
        }
    }
}


@Composable
internal fun FamilyPeople(data: FamilyData, model: AppModel) {
    val c = LocalFamilyColors.current
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Member?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = ListPadding) {
        item {
            Column(Modifier.fillMaxWidth().padding(top = 13.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(Res.string.family_people_hint),
                    fontSize = 13.sp, color = c.textSecondary,
                )
                OutlinedButton(onClick = { adding = true }, modifier = Modifier.heightIn(min = 55.dp)) {
                    Text("Person hinzufügen")
                }
            }
        }
        items(data.members, key = { "p-${it.id}" }) { member ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(Radius.Card))
                    .background(c.card)
                    .clickable { model.people.openPortfolio(member.id) }.padding(start = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PersonDot(member, 34.dp)
                Column(Modifier.padding(start = 13.dp, top = 13.dp, bottom = 13.dp).weight(1f)) {
                    Text(memberName(member, data), color = c.text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                    val kind = if (member.kind == MemberKind.CHILD) "Kind" else "Erwachsen"
                    val device = if (member.hasDevice) "eigenes Handy" else "ohne eigenes Handy"
                    val tasks = PersonTiles.openTasks(data, member).size
                    val count = if (member.kind == MemberKind.CHILD) Res.string.family_concerns_count
                    else Res.string.family_open_count
                    Text("$kind · $device · ${stringResource(count, tasks)}", color = c.textTertiary, fontSize = 12.sp)
                }
                Text(
                    "Ändern",
                    Modifier.heightIn(min = 55.dp).clickable { editing = member }
                        .padding(horizontal = 13.dp, vertical = 13.dp),
                    color = c.accent, fontSize = 13.sp,
                )
            }
        }
    }

    if (adding) MemberDialog(null, data, onDismiss = { adding = false }) { name, _, kind ->
        model.addMember(name, kind)
        adding = false
    }
    editing?.let { m ->
        MemberDialog(m, data, onDismiss = { editing = null }, onRemove = if (m.id != data.selfId) ({ model.removeMember(m.id); editing = null }) else null) { name, color, kind ->
            model.updateMember(m.id, name, color, kind)
            editing = null
        }
    }
}

@Composable
private fun MemberDialog(
    member: Member?,
    data: FamilyData,
    onDismiss: () -> Unit,
    onRemove: (() -> Unit)? = null,
    onSave: (String, Int, MemberKind) -> Unit,
) {
    val c = LocalFamilyColors.current
    var name by remember { mutableStateOf(member?.name ?: "") }
    var kind by remember { mutableStateOf(member?.kind ?: MemberKind.ADULT) }
    var color by remember { mutableStateOf(member?.colorIndex ?: 0) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (member == null) "Person hinzufügen" else "Person ändern") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true)
                // One radio group with whole-option targets of at least 48 dp (P1-6).
                Row(Modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
                    listOf(MemberKind.ADULT to "Erwachsen", MemberKind.CHILD to "Kind").forEach { (k, label) ->
                        Row(
                            Modifier.heightIn(min = 55.dp)
                                .selectable(selected = kind == k, role = Role.RadioButton) { kind = k }
                                .padding(end = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = kind == k, onClick = null)
                            Text(label, Modifier.padding(start = 8.dp))
                        }
                    }
                }
                if (member != null) {
                    Text("Farbe", fontSize = 13.sp, color = c.textSecondary)
                    ColorChoice(member.copy(name = name.ifBlank { member.name }), color) { color = it }
                }
                if (member == null) {
                    Text(
                        "Ohne eigenes Handy (Kind, Oma) genügt der Name.",
                        fontSize = 12.sp, color = c.textTertiary,
                    )
                    InviteWithPhoneButton(onDismiss)
                }
                if (onRemove != null) {
                    TextButton(onClick = onRemove) { Text("Aus der Familie entfernen", color = c.textSecondary) }
                }
            }
        },
        confirmButton = {
            if (Choices.saveMember(member, name, color, kind)) {
                TextButton(onClick = { onSave(name, color, kind) }) { Text("Speichern") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Abbrechen") } },
    )
}

/** Family knowledge: everything ever captured, including done and dismissed things. */
@Composable
fun SearchScreen(data: FamilyData, model: AppModel, photos: PhotoLoader?) {
    val c = LocalFamilyColors.current
    var query by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }
    val results = Views.search(data, query)
    val contacts = ContactViews.searchContacts(data, query)
    Column(Modifier.fillMaxSize().padding(horizontal = 13.dp)) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Suchen in allem, auch Erledigtem") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 13.dp),
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = NavBarSpace)) {
            if (contacts.isNotEmpty()) {
                item { SectionHeader(stringResource(Res.string.search_contacts), contacts.size) }
                items(contacts, key = { it.id }) { contact -> ContactRow(contact, data, model) }
            }
            if (query.isNotBlank() && results.isEmpty() && contacts.isEmpty()) item { EmptyNote("Nichts gefunden.") }
            if (query.isBlank()) item { EmptyNote("${data.items.size} Einträge durchsuchbar.") }
            items(results, key = { it.id }) { item ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 5.dp).clip(RoundedCornerShape(Radius.Card))
                        .background(c.card)
                        .clickable { open = item.id }.padding(13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(item.title, color = c.text, fontSize = 15.sp, maxLines = 2)
                        item.due?.let {
                            val due = DateFormat.short(it)
                            Text(due, color = c.text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusLabel(item, data)
                            Text(ago(item.createdMs, model.repo.now()), color = c.textTertiary, fontSize = 12.sp)
                        }
                    }
                    PersonDot(data.member(item.assignee), 21.dp)
                }
            }
        }
    }
    OpenedDialog(open, data, model, photos) { open = null }
}
