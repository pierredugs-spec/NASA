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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.ui.layout.ContentScale
import coil3.compose.AsyncImage
import android.text.Html



val NASAblue = Color(0xFF1565C0)
val NASAlightBlue = Color(0xFF42A5F5)
val NASAorange = Color(0xFFFF9800)
val NASAbackground = Color(0xFFE3F2FD)

class MainActivity : ComponentActivity() {
    var response: ResponseData? by mutableStateOf(null)

    private var images: List<ResponseData> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var serverResponse by remember { mutableStateOf("Loading...") }
            Log.d("xavier", serverResponse)
            LaunchedEffect(true) {
                serverResponse = try {
                    images = withContext(Dispatchers.IO) {
                    getApodImage()
                }
                            response = images.randomOrNull()

                            println(">>>>> Raw JSON: $response")
                            response.toString()
                    } catch (exception: Exception) {
                        "Error: $exception"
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
                    ) {
                        Text(
                            text = "Pierce",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        response?.let { image ->
                            NasaImageCard(
                                image = image,
                                onRandomClick = {
                                    val choices = images.filter {
                                        it.date != response?.date || it.url != response?.url
                                    }
                                    if (choices.isNotEmpty()) {
                                        response = choices.random()
                                    }
                                }
                            )
                        }

                    }
                }
            }
        }
    }

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            json(Json { ignoreUnknownKeys = true })
        }
    }

    private suspend fun getApodImage(apiKey: String = "DEMO_KEY"): List<ResponseData> = client.get(
        "https://science.nasa.gov/wp-json/wp/v2/apod-basic/?api_key=${apiKey}"
    ) {
        url {
            // parameter("date", date) // YYYY-MM-DD
        }
    }.body()

}

@Composable
fun NasaImageCard(
    image: ResponseData,
    onRandomClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            AsyncImage(
                model = image.hdurl.takeIf { it.isNotBlank() }
                    ?: image.url,
                contentDescription = image.title,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(240.dp),
                contentScale = ContentScale.Fit
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = image.title,
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = Html.fromHtml(
                        image.credit,
                        Html.FROM_HTML_MODE_LEGACY
                    ).toString(),
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Text(text = image.date)
            }
            Spacer(modifier = Modifier.height(16.dp))

            Button(
                onClick = onRandomClick
            ) {
                Text("Random image")
            }
        }
    }
}