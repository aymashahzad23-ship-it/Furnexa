package com.example.furnexa.ui.navigation

import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.furnexa.SupabaseConfig
import com.example.furnexa.ui.admin.AdminDashboardScreen
import com.example.furnexa.ui.admin.AdminFurnitureFormScreen
import com.example.furnexa.ui.admin.AdminFurnitureListScreen
import com.example.furnexa.ui.admin.AdminFurnitureViewModel
import com.example.furnexa.ui.auth.AuthState
import com.example.furnexa.ui.auth.AuthViewModel
import com.example.furnexa.ui.catalog.CatalogUiState
import com.example.furnexa.ui.catalog.FurnitureViewModel
import com.example.furnexa.ui.chatbot.ChatbotViewModel
import com.example.furnexa.ui.layout.RoomLayoutViewModel
import com.example.furnexa.ui.recommendation.RecommendationUiState
import com.example.furnexa.ui.recommendation.RecommendationViewModel
import com.example.furnexa.ui.room.RoomConfigViewModel
import com.example.furnexa.ui.screens.ChatbotScreen
import com.example.furnexa.ui.screens.Furniture3DViewerScreen
import com.example.furnexa.ui.screens.FurnitureCatalogueScreen
import com.example.furnexa.ui.screens.FurnitureDetailScreen
import com.example.furnexa.ui.screens.LoginScreen
import com.example.furnexa.ui.screens.RecommendationScreen
import com.example.furnexa.ui.screens.RegisterScreen
import com.example.furnexa.ui.screens.RoomConfigScreen
import com.example.furnexa.ui.screens.RoomLayoutScreen
import com.example.furnexa.ui.screens.RoomSummaryScreen
import com.example.furnexa.ui.screens.UserHomeScreen
import com.example.furnexa.ui.screens.UserUploadsScreen
import com.example.furnexa.ui.uploads.UserUploadsViewModel
import io.github.jan.supabase.auth.auth

sealed class Screen(val route: String) {
    object Login : Screen("login")
    object Register : Screen("register")
    object Home : Screen("home")
}

@Composable
fun FurnexaNavGraph(
    viewModel: AuthViewModel = viewModel()
) {
    val navController = rememberNavController()
    val authState by viewModel.authState.collectAsState()

    Log.d("FURNEXA_AUTH", "FurnexaNavGraph composing with authState: $authState")

    when (authState) {
        is AuthState.Loading -> {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "FURNEXA",
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Furniture Design & Visualization",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(32.dp))
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(24.dp))
                        Button(
                            onClick = { viewModel.checkSession() },
                            modifier = Modifier.width(160.dp)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        }
        is AuthState.Unauthenticated -> {
            NavHost(
                navController = navController,
                startDestination = Screen.Login.route
            ) {
                composable(Screen.Login.route) {
                    LoginScreen(
                        viewModel = viewModel,
                        onNavigateToRegister = {
                            viewModel.clearUiState()
                            navController.navigate(Screen.Register.route)
                        }
                    )
                }
                composable(Screen.Register.route) {
                    RegisterScreen(
                        viewModel = viewModel,
                        onNavigateToLogin = {
                            viewModel.clearUiState()
                            navController.popBackStack()
                        }
                    )
                }
            }
        }
        is AuthState.Authenticated -> {
            val auth = authState as AuthState.Authenticated
            val email = auth.email
            val isAdmin = auth.isAdmin

            if (isAdmin) {
                AdminNavGraph(
                    email = email,
                    authViewModel = viewModel
                )
            } else {
                AuthenticatedNavGraph(
                    email = email,
                    authViewModel = viewModel
                )
            }
        }
        is AuthState.Error -> {
            NavHost(
                navController = navController,
                startDestination = Screen.Login.route
            ) {
                composable(Screen.Login.route) {
                    LoginScreen(
                        viewModel = viewModel,
                        onNavigateToRegister = {
                            viewModel.clearUiState()
                            navController.navigate(Screen.Register.route)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun AdminNavGraph(
    email: String,
    authViewModel: AuthViewModel
) {
    val navController = rememberNavController()
    val adminViewModel: AdminFurnitureViewModel = viewModel()

    NavHost(
        navController = navController,
        startDestination = "admin_dashboard"
    ) {
        composable("admin_dashboard") {
            AdminDashboardScreen(
                email = email,
                viewModel = adminViewModel,
                authViewModel = authViewModel,
                onNavigateToList = { navController.navigate("admin_list") },
                onNavigateToAdd = { navController.navigate("admin_form") }
            )
        }
        composable("admin_list") {
            AdminFurnitureListScreen(
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() },
                onAdd = { navController.navigate("admin_form") },
                onEdit = { furnitureId -> navController.navigate("admin_form/$furnitureId") }
            )
        }
        composable("admin_form") {
            AdminFurnitureFormScreen(
                furnitureId = null,
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable("admin_form/{furnitureId}") { backStackEntry ->
            val furnitureId = backStackEntry.arguments?.getString("furnitureId")?.toIntOrNull()
            AdminFurnitureFormScreen(
                furnitureId = furnitureId,
                viewModel = adminViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
fun AuthenticatedNavGraph(
    email: String,
    authViewModel: AuthViewModel
) {
    val navController = rememberNavController()
    val furnitureViewModel: FurnitureViewModel = viewModel()
    val roomConfigViewModel: RoomConfigViewModel = viewModel()
    val roomLayoutViewModel: RoomLayoutViewModel = viewModel()
    val userUploadsViewModel: UserUploadsViewModel = viewModel()
    val userId = SupabaseConfig.client.auth.currentUserOrNull()?.id ?: email

    NavHost(
        navController = navController,
        startDestination = "home"
    ) {
        composable("home") {
            UserHomeScreen(
                email = email,
                authViewModel = authViewModel,
                onNavigateToCatalog = { navController.navigate("catalog") },
                onNavigateToRoomConfig = {
                    roomConfigViewModel.clearError()
                    navController.navigate("room_config")
                },
                onNavigateToChatbot = {
                    navController.navigate("chatbot")
                },
                onNavigateToUploads = {
                    navController.navigate("user_uploads")
                }
            )
        }
        composable("user_uploads") {
            UserUploadsScreen(
                email = email,
                userId = userId,
                viewModel = userUploadsViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable("catalog") {
            FurnitureCatalogueScreen(
                email = email,
                viewModel = furnitureViewModel,
                authViewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onItemClick = { furnitureId ->
                    navController.navigate("detail/$furnitureId")
                },
                onConfigureRoom = {
                    roomConfigViewModel.clearError()
                    navController.navigate("room_config")
                }
            )
        }
        composable("detail/{furnitureId}") { backStackEntry ->
            val furnitureId = backStackEntry.arguments?.getString("furnitureId")?.toIntOrNull() ?: 0
            FurnitureDetailScreen(
                furnitureId = furnitureId,
                viewModel = furnitureViewModel,
                onBack = { navController.popBackStack() },
                onNavigateTo3D = { id ->
                    navController.navigate("viewer3d/$id")
                }
            )
        }
        composable("viewer3d/{furnitureId}") { backStackEntry ->
            val furnitureId = backStackEntry.arguments?.getString("furnitureId")?.toIntOrNull() ?: 0
            val uiState by furnitureViewModel.uiState.collectAsState()
            val item = remember(uiState, furnitureId) {
                if (uiState is CatalogUiState.Success) {
                    (uiState as CatalogUiState.Success).items.find { it.id == furnitureId }
                } else {
                    null
                }
            }
            Furniture3DViewerScreen(
                furnitureName = item?.name ?: "Furniture",
                modelUrl = item?.model3dUrl ?: "",
                onBack = { navController.popBackStack() }
            )
        }
        composable("room_config") {
            RoomConfigScreen(
                viewModel = roomConfigViewModel,
                onBack = { navController.popBackStack() },
                onProceedToSummary = {
                    navController.navigate("room_summary")
                }
            )
        }
        composable("room_summary") {
            RoomSummaryScreen(
                viewModel = roomConfigViewModel,
                onEdit = { navController.popBackStack() },
                onFindFurniture = {
                    navController.navigate("recommendations")
                },
                onReturnToCatalog = {
                    navController.popBackStack("home", inclusive = false)
                }
            )
        }
        composable("recommendations") {
            val config by roomConfigViewModel.config.collectAsState()
            val recommendationViewModel: RecommendationViewModel = viewModel()
            LaunchedEffect(config) {
                recommendationViewModel.loadRecommendations(config)
            }
            RecommendationScreen(
                viewModel = recommendationViewModel,
                onBack = { navController.popBackStack() },
                onItemClick = { furnitureId ->
                    navController.navigate("detail/$furnitureId")
                },
                onViewLayout = {
                    val state = recommendationViewModel.uiState.value
                    if (state is RecommendationUiState.Success) {
                        val selected = state.recommendedItems.filter { state.selectedItemIds.contains(it.id) }
                        roomLayoutViewModel.generateLayout(state.roomConfig, selected)
                        navController.navigate("room_layout")
                    }
                }
            )
        }
        composable("room_layout") {
            RoomLayoutScreen(
                viewModel = roomLayoutViewModel,
                onBack = { navController.popBackStack() },
                onNavigateTo3D = { id ->
                    navController.navigate("viewer3d/$id")
                }
            )
        }
        composable("chatbot") {
            val chatbotViewModel: ChatbotViewModel = viewModel()
            ChatbotScreen(
                viewModel = chatbotViewModel,
                userId = userId,
                onBack = { navController.popBackStack() },
                onItemClick = { furnitureId ->
                    navController.navigate("detail/$furnitureId")
                }
            )
        }
    }
}
