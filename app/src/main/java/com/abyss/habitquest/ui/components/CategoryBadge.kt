package com.abyss.habitquest.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abyss.habitquest.data.model.Category
import com.abyss.habitquest.ui.theme.*

@Composable
fun CategoryBadge(categoryName: String, modifier: Modifier = Modifier) {
    val category = Category.values().firstOrNull { it.displayName.equals(categoryName, true) }
    val color = when (category) {
        Category.CODING -> CategoryCoding
        Category.LEARNING -> CategoryLearning
        Category.FITNESS -> CategoryFitness
        Category.CAREER -> CategoryCareer
        Category.READING -> CategoryReading
        Category.PERSONAL -> CategoryPersonal
        Category.STUDY -> CategoryStudy
        Category.FOCUS -> CategoryFocus
        null -> Color.Gray
    }

    val icon: ImageVector = when (category) {
        Category.CODING -> Icons.Default.Code
        Category.LEARNING -> Icons.Default.School
        Category.FITNESS -> Icons.Default.FitnessCenter
        Category.CAREER -> Icons.Default.Work
        Category.READING -> Icons.Default.MenuBook
        Category.STUDY -> Icons.Default.Book
        Category.FOCUS -> Icons.Default.CenterFocusStrong
        Category.PERSONAL, null -> Icons.Default.Person
    }

    Row(
        modifier = modifier
            .background(color.copy(alpha = 0.15f), shape = RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = categoryName,
            color = color,
            fontSize = 11.sp,
            modifier = Modifier.padding(bottom = 1.dp)
        )
    }
}
