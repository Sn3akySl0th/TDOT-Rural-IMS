package com.tdot.incidentassist.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tdot.incidentassist.ui.theme.TdotAmber
import com.tdot.incidentassist.ui.theme.TdotBorder
import com.tdot.incidentassist.ui.theme.TdotNavyLight
import com.tdot.incidentassist.ui.theme.TdotText
import com.tdot.incidentassist.ui.theme.TdotTextMuted

@Composable
fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TdotText,
    unfocusedTextColor = TdotText,
    focusedContainerColor = TdotNavyLight,
    unfocusedContainerColor = TdotNavyLight,
    focusedBorderColor = TdotAmber,
    unfocusedBorderColor = TdotBorder,
    focusedLabelColor = TdotAmber,
    unfocusedLabelColor = TdotTextMuted,
    cursorColor = TdotAmber
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BigDropdownField(
    label: String,
    selectedValue: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Tap to select…"
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedValue,
            onValueChange = {},
            readOnly = true,
            label = { Text(label, fontWeight = FontWeight.SemiBold) },
            placeholder = { Text(placeholder, color = TdotTextMuted) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            colors = fieldColors(),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .heightIn(min = 58.dp),
            singleLine = true
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Text(
                            text = option,
                            fontSize = 17.sp,
                            fontWeight = if (option == selectedValue) FontWeight.Bold else FontWeight.Normal
                        )
                    },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    },
                    modifier = Modifier.heightIn(min = 52.dp)
                )
            }
        }
    }
}

@Composable
fun BigDropdownWithCustom(
    label: String,
    selectedOption: String,
    customValue: String,
    customOptionLabel: String,
    options: List<String>,
    onOptionSelected: (String) -> Unit,
    onCustomValueChanged: (String) -> Unit,
    customPlaceholder: String,
    modifier: Modifier = Modifier,
    onSaveCustomOption: (() -> Unit)? = null
) {
    Column(modifier = modifier.fillMaxWidth()) {
        BigDropdownField(
            label = label,
            selectedValue = selectedOption,
            options = options,
            onSelected = onOptionSelected
        )
        if (selectedOption == customOptionLabel) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customValue,
                    onValueChange = onCustomValueChanged,
                    label = { Text("Custom $label") },
                    placeholder = { Text(customPlaceholder, color = TdotTextMuted) },
                    colors = fieldColors(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp),
                    singleLine = true
                )
                if (onSaveCustomOption != null && customValue.isNotBlank()) {
                    Spacer(Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onSaveCustomOption,
                        border = BorderStroke(1.dp, TdotAmber),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.heightIn(min = 56.dp)
                    ) {
                        Text("Save", color = TdotAmber, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
