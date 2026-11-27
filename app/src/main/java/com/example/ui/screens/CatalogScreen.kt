package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.Product
import com.example.ui.components.ProductCard
import com.example.ui.localization.SkStrings
import com.example.ui.viewmodel.ShopUiState
import com.example.ui.viewmodel.SortOption

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(
    state: ShopUiState,
    strings: SkStrings,
    onSearchChange: (String) -> Unit,
    onCategorySelect: (String) -> Unit,
    onApplyFilters: (String?, Long, Double, SortOption) -> Unit,
    onResetFilters: () -> Unit,
    onOpenProduct: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit,
    onQuickAdd: (Product) -> Unit
) {
    var showFilterSheet by remember { mutableStateOf(false) }

    val categories = listOf("All") + state.categories.filter { it.active }.map { it.slug }
    val products = state.filteredProducts

    Column(modifier = Modifier.fillMaxSize()) {
        // Search + Filter Trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchPlaceholder, maxLines = 1) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("catalog_search_input")
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = { showFilterSheet = true },
                modifier = Modifier.testTag("catalog_filter_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = strings.filterTitle,
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }

        // Category filter chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(categories) { cat ->
                FilterChip(
                    selected = state.selectedCategory.equals(cat, ignoreCase = true),
                    onClick = { onCategorySelect(cat) },
                    label = { Text(strings.categoryLabel(cat)) },
                    modifier = Modifier.testTag("catalog_cat_$cat")
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        if (products.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = strings.noProductsFound,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = onResetFilters,
                        modifier = Modifier.testTag("catalog_reset_empty")
                    ) {
                        Text(strings.resetFilters)
                    }
                }
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val cols = when {
                    maxWidth >= 900.dp -> 4
                    maxWidth >= 600.dp -> 3
                    else -> 2
                }
                val chunked = products.chunked(cols)
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(chunked) { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            for (p in rowItems) {
                                ProductCard(
                                    product = p,
                                    isWishlisted = state.wishlistProductIds.contains(p.id),
                                    strings = strings,
                                    onClick = { onOpenProduct(p) },
                                    onToggleWishlist = { onToggleWishlist(p) },
                                    onQuickAdd = { onQuickAdd(p) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            repeat(cols - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        var tempSize by remember { mutableStateOf(state.selectedSizeFilter) }
        var tempMaxPrice by remember { mutableFloatStateOf(state.maxPriceFilter.toFloat()) }
        var tempSort by remember { mutableStateOf(state.sortOption) }

        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                Text(strings.filterTitle, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(16.dp))

                Text(strings.sortBy, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val sortChoices = listOf(
                        SortOption.FEATURED to strings.sortPopular,
                        SortOption.PRICE_LOW to strings.sortPriceLow,
                        SortOption.PRICE_HIGH to strings.sortPriceHigh,
                        SortOption.TOP_RATED to strings.sortRating
                    )
                    sortChoices.forEach { (opt, label) ->
                        FilterChip(
                            selected = tempSort == opt,
                            onClick = { tempSort = opt },
                            label = { Text(label) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(strings.selectSize, style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(6.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("S", "M", "L", "XL", "XXL", "41", "42").forEach { sz ->
                        FilterChip(
                            selected = tempSize == sz,
                            onClick = { tempSize = if (tempSize == sz) null else sz },
                            label = { Text(sz) }
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "${strings.priceRange}: ${SkStrings.formatTaka(tempMaxPrice.toLong())}",
                    style = MaterialTheme.typography.labelLarge
                )
                Slider(
                    value = tempMaxPrice,
                    onValueChange = { tempMaxPrice = it },
                    valueRange = 500f..10000f
                )

                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onResetFilters()
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.resetFilters)
                    }
                    Button(
                        onClick = {
                            onApplyFilters(tempSize, tempMaxPrice.toLong(), 0.0, tempSort)
                            showFilterSheet = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(strings.applyFilters)
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}
