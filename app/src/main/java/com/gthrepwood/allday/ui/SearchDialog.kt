package com.gthrepwood.allday.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gthrepwood.allday.R
import com.gthrepwood.allday.data.Todo
import java.util.Locale

/** Dialog that asks for a query and searches all todo fields, showing full data of matches. */
@Composable
fun SearchDialog(todos: List<Todo>, onOpen: (Todo) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember(query, todos) { searchTodos(todos, query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_search)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.search_hint)) },
                    singleLine = true
                )
                Box(Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    if (query.isBlank()) {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.search_hint),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (results.isEmpty()) {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            Text(
                                stringResource(R.string.search_no_results),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(Modifier.fillMaxWidth()) {
                            items(results, key = { it.id }) { todo ->
                                SearchResultRow(todo, onClick = { onOpen(todo) })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.close))
            }
        }
    )
}

/** Case-insensitive search across every field of a todo. */
private fun searchTodos(todos: List<Todo>, query: String): List<Todo> {
    val q = query.trim().lowercase(Locale.getDefault())
    if (q.isEmpty()) return emptyList()
    return todos.filter { todo ->
        listOf(
            todo.id,
            todo.datastore,
            todo.key,
            todo.text,
            todo.notes,
            todo.emoji,
            todo.done.toString(),
            todo.created.toString(),
            todo.color.toString()
        ).any { it.lowercase(Locale.getDefault()).contains(q) }
    }
}

@Composable
private fun SearchResultRow(todo: Todo, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 8.dp)) {
        Text(
            text = (if (todo.emoji.isNotBlank()) "${todo.emoji} " else "") +
                (if (todo.done) "✓ " else "") + todo.text,
            style = MaterialTheme.typography.bodyLarge
        )
        if (todo.notes.isNotBlank()) {
            Text("Notes: ${todo.notes}", style = MaterialTheme.typography.bodySmall)
        }
        HorizontalDivider(Modifier.padding(top = 4.dp))
    }
}