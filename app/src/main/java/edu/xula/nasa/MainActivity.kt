package edu.xula.nasa

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import edu.xula.nasa.ui.theme.NASATheme
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Card
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import android.text.Html
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.carousel.HorizontalMultiBrowseCarousel
import androidx.compose.material3.carousel.rememberCarouselState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.jsonPrimitive
import io.ktor.client.request.parameter
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.OutlinedTextField
import kotlinx.serialization.json.jsonArray
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Work
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.School
import androidx.compose.ui.graphics.vector.ImageVector
import java.text.NumberFormat


val NASAblue = Color(0xFF1565C0)
val NASAlightBlue = Color(0xFF42A5F5)
val NASAorange = Color(0xFFFF9800)
val NASAbackground = Color(0xFFE3F2FD)

class MainActivity : ComponentActivity() {
    private var images by mutableStateOf<List<ResponseData>>(emptyList())
    private var censusStates by mutableStateOf<List<CensusData>>(emptyList())
    private var availableStates by mutableStateOf<List<StateInfo>>(emptyList())

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val scope = rememberCoroutineScope()
            var censusError by remember { mutableStateOf<String?>(null) }
            var censusLoading by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                try {
                    images = withContext(Dispatchers.IO) {
                        getApodImage()
                    }
                } catch (exception: Exception) {
                    Log.e("xavier", "NASA API error", exception)
                }

                try {
                    availableStates = withContext(Dispatchers.IO) {
                        getStates()
                    }

                    val louisiana = availableStates.find {
                        it.name == "Louisiana"
                    }
                    val texas = availableStates.find {
                        it.name == "Texas"
                    }

                    if (louisiana != null && texas != null) {
                        censusLoading = true
                        censusStates = withContext(Dispatchers.IO) {
                            getCensusData(louisiana, texas)
                        }
                    }
                } catch (exception: Exception) {
                    censusError = "${exception.javaClass.simpleName}: $exception"
                    Log.e("xavier", "Census API error", exception)
                } finally {
                    censusLoading = false
                }
            }
            NASATheme {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background
                ) { innerPadding ->

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .background(MaterialTheme.colorScheme.background)
                                .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = "Pierce",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        if (images.isNotEmpty()) {
                            NasaImageCarousel(images)
                        }
                        CensusComparison(
                            states = censusStates,
                            availableStates = availableStates,
                            loading = censusLoading,
                            error = censusError,
                            onCompare = { first, second ->
                                scope.launch {
                                    censusLoading = true
                                    censusError = null
                                    censusStates = emptyList()

                                    try {
                                        censusStates = withContext(Dispatchers.IO) {
                                            getCensusData(first, second)
                                        }
                                    } catch (exception: Exception) {
                                        censusError = "Unable to compare states."
                                        Log.e(
                                            "xavier",
                                            "Census comparison error",
                                            exception
                                        )
                                    } finally {
                                        censusLoading = false
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }
    }


    private suspend fun getApodImage(apiKey: String = "DEMO_KEY"): List<ResponseData> = client.get(
        "https://science.nasa.gov/wp-json/wp/v2/apod-basic/?api_key=${apiKey}"
    ) { url {
        }
    }.body()

    private suspend fun getStates(): List<StateInfo> {
        val response = client.get(
            "https://api.census.gov/data/2024/acs/acs5/profile"
        ) {
            parameter("get", "NAME")
            parameter("for", "state:*")
            parameter("key", BuildConfig.CENSUS_API_KEY)

        }.bodyAsText()
        Log.d("xavier", "States response: $response")

        val rows = Json.parseToJsonElement(response).jsonArray

        return rows.drop(1).map { row ->
            val values = row.jsonArray

            StateInfo(
                name = values[0].jsonPrimitive.content,
                code = values[1].jsonPrimitive.content
            )
        }
            .filter { it.code != "11" && it.code != "72" }
            .sortedBy { it.name }

}

    private suspend fun getCensusData(
        firstState: StateInfo,
        secondState: StateInfo
    ): List<CensusData> {

        val response = client.get(
            "https://api.census.gov/data/2024/acs/acs5/profile"
        ) {
            parameter(
                "get",
                "NAME,DP03_0004PE,DP03_0062E,DP02_0068PE"
            )
            parameter(
                "for",
                "state:${firstState.code},${secondState.code}"
            )
            parameter("key", BuildConfig.CENSUS_API_KEY)
        }.bodyAsText()
        Log.d("xavier", "Comparison response: $response")

        val rows = Json.parseToJsonElement(response).jsonArray

        return rows.drop(1).map { row ->
            val values = row.jsonArray

            CensusData(
                state = values[0].jsonPrimitive.content,
                employed = values[1].jsonPrimitive.content.toDouble(),
                medianIncome = values[2].jsonPrimitive.content.toInt(),
                bachelorsPercent = values[3].jsonPrimitive.content.toDouble()
            )
        }
    }
    override fun onDestroy() {
        client.close()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StateDropdown(
    label: String,
    selectedState: StateInfo?,
    availableStates: List<StateInfo>,
    onStateSelected: (StateInfo) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = {
            if (availableStates.isNotEmpty()) {
                expanded = !expanded
            }
        }
    ) {
        OutlinedTextField(
            value = selectedState?.name ?: "",
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(
                    expanded = expanded
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(
                    ExposedDropdownMenuAnchorType.PrimaryNotEditable
                )
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            availableStates.forEach { state ->
                DropdownMenuItem(
                    text = { Text(state.name) },
                    onClick = {
                        onStateSelected(state)
                        expanded = false
                    }
                )
            }
        }
    }
}
@Composable
fun CensusComparison(
    states: List<CensusData>,
    availableStates: List<StateInfo>,
    loading: Boolean,
    error: String?,
    onCompare: (StateInfo, StateInfo) -> Unit
) {
    var firstState by remember {
        mutableStateOf<StateInfo?>(null)
    }
    var secondState by remember {
        mutableStateOf<StateInfo?>(null)
    }

    LaunchedEffect(availableStates) {
        if (firstState == null) {
            firstState = availableStates.find {
                it.name == "Louisiana"
            }
        }
        if (secondState == null) {
            secondState = availableStates.find {
                it.name == "Texas"
            }
        }
    }

    val first = states.find { it.state == firstState?.name }
    val second = states.find { it.state == secondState?.name }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Census State Comparison",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(modifier = Modifier.height(12.dp))

            StateDropdown(
                label = "First State",
                selectedState = firstState,
                availableStates = availableStates,
                onStateSelected = { firstState = it }
            )

            Spacer(modifier = Modifier.height(8.dp))

            StateDropdown(
                label = "Second State",
                selectedState = secondState,
                availableStates = availableStates,
                onStateSelected = { secondState = it }
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    val a = firstState
                    val b = secondState
                    if (a != null && b != null) {
                        onCompare(a, b)
                    }
                },
                enabled = firstState != null &&
                        secondState != null &&
                        firstState != secondState &&
                        !loading
            ) {
                Text("Compare States")
            }

            if (loading) {
                Spacer(modifier = Modifier.height(8.dp))
                CircularProgressIndicator()
            }

            if (error != null) {
                Text(
                    text = error,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (first != null && second != null) {
                Spacer(modifier = Modifier.height(16.dp))

                ComparisonMetric(
                    title = "Employment Rate",
                    firstName = first.state,
                    secondName = second.state,
                    firstValue = first.employed,
                    secondValue = second.employed,
                    firstDisplay = "%.1f%%".format(first.employed),
                    secondDisplay = "%.1f%%".format(second.employed),
                    icon = Icons.Filled.Work
                )

                ComparisonMetric(
                    title = "Median Household Income",
                    firstName = first.state,
                    secondName = second.state,
                    firstValue = first.medianIncome.toDouble(),
                    secondValue = second.medianIncome.toDouble(),
                    firstDisplay = "$" +
                            NumberFormat.getIntegerInstance()
                                .format(first.medianIncome),
                    secondDisplay = "$" +
                            NumberFormat.getIntegerInstance()
                                .format(second.medianIncome),
                    icon = Icons.Filled.AttachMoney
                )

                ComparisonMetric(
                    title = "Bachelor's Degree or Higher",
                    firstName = first.state,
                    secondName = second.state,
                    firstValue = first.bachelorsPercent,
                    secondValue = second.bachelorsPercent,
                    firstDisplay = "${first.bachelorsPercent}%",
                    secondDisplay = "${second.bachelorsPercent}%",
                    icon = Icons.Filled.School
                )
            }
        }
    }
}

@Composable
fun ComparisonMetric(
    title: String,
    firstName: String,
    secondName: String,
    firstValue: Double,
    secondValue: Double,
    firstDisplay: String,
    secondDisplay: String,
    icon: ImageVector
) {
    val green = Color(0xFF2E7D32)
    val normal = MaterialTheme.colorScheme.onSurface

    Column(modifier = Modifier.padding(vertical = 12.dp)) {
        Row {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = MaterialTheme.colorScheme.primary
            )

            Spacer(modifier = Modifier.width(8.dp))

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "$firstName: $firstDisplay" +
                    if (firstValue > secondValue) " ↑" else "",
            color = if (firstValue > secondValue) green else normal
        )

        Text(
            text = "$secondName: $secondDisplay" +
                    if (secondValue > firstValue) " ↑" else "",
            color = if (secondValue > firstValue) green else normal
        )
    }
}
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NasaImageCarousel(images: List<ResponseData>) {
    val carouselState = rememberCarouselState { images.size }

    HorizontalMultiBrowseCarousel(
        state = carouselState,
        preferredItemWidth = 300.dp,
        itemSpacing = 8.dp,
        contentPadding = PaddingValues(horizontal = 16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(420.dp)
    ) { index ->
        val image = images[index]

        Card(modifier = Modifier.fillMaxHeight()) {
            Column(modifier = Modifier.padding(12.dp)) {
                AsyncImage(
                    model = image.hdurl.takeIf { it.isNotBlank() }
                        ?: image.url,
                    contentDescription = image.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp),
                    contentScale = ContentScale.Crop
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = image.title,
                    style = MaterialTheme.typography.titleMedium
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = image.date,
                    style = MaterialTheme.typography.bodySmall
                )

                Text(
                    text = Html.fromHtml(
                        image.credit,
                        Html.FROM_HTML_MODE_LEGACY
                    ).toString(),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}