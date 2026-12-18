package com.example.furnexa.ui.navigation

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.furnexa.SupabaseConfig
import com.example.furnexa.ui.admin.AdminDashboardScreen
import com.example.furnexa.ui.admin.AdminFurnitureFormScreen
import com.example.furnexa.ui.admin.AdminFurnitureListScreen
import com.example.furnexa.ui.admin.AdminFurnitureViewModel
import com.example.furnexa.ui.admin.AdminNotificationsScreen
import com.example.furnexa.ui.admin.AdminProfileScreen
import com.example.furnexa.ui.auth.AuthState
import com.example.furnexa.ui.auth.AuthViewModel
import com.example.furnexa.ui.catalog.CatalogUiState
import com.example.furnexa.ui.catalog.FurnitureViewModel
import com.example.furnexa.ui.chatbot.ChatbotViewModel
import com.example.furnexa.ui.layout.RoomLayoutViewModel
import com.example.furnexa.ui.recommendation.RecommendationUiState
import com.example.furnexa.ui.recommendation.RecommendationViewModel
import com.example.furnexa.ui.room.RoomConfigViewModel
import com.example.furnexa.ui.room.SavedDesignViewModel
import com.example.furnexa.ui.screens.ChatbotScreen
import com.example.furnexa.ui.screens.Furniture3DViewerScreen
import com.example.furnexa.ui.screens.FurnitureCatalogueScreen
import com.example.furnexa.ui.screens.FurnitureDetailScreen
import com.example.furnexa.ui.screens.LoginScreen
import com.example.furnexa.ui.screens.RecommendationScreen
import com.example.furnexa.ui.screens.RegisterScreen
import com.example.furnexa.ui.screens.RoomAnalysisConfirmationScreen
import com.example.furnexa.ui.screens.RoomConfigScreen
import com.example.furnexa.ui.screens.RoomSummaryScreen
import com.example.furnexa.ui.screens.RoomVisualisationScreen
import com.example.furnexa.ui.screens.SavedDesignsScreen
import com.example.furnexa.ui.screens.SplashScreen
import com.example.furnexa.ui.screens.UserHomeScreen
import com.example.furnexa.ui.screens.UserProfileScreen
import com.example.furnexa.ui.screens.UserUploadsScreen
import com.example.furnexa.ui.uploads.UserUploadsViewModel
import io.github.jan.supabase.auth.auth

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Login : Screen("login")
    object Register : Screen("register")
}

@Composable
fun FurnexaNavGraph(
    viewModel: AuthViewModel = viewModel()
) {
    val navController = rememberNavController()
    val authState by viewModel.authState.collectAsState()

    Log.d("FURNEXA_AUTH", "FurnexaNavGraph composing with authState: $authState")

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                onTimeout = {
                    when (val state = authState) {
                        is AuthState.Authenticated -> {
                            if (state.isAdmin) {
                                navController.navigate("admin_dashboard_root") {
                                    popUpTo(Screen.Splash.route) { inclusive = true }
                                }
                            } else {
                                navController.navigate("user_home_root") {
                                    popUpTo(Screen.Splash.route) { inclusive = true }
                                }
                            }
                        }

                        is AuthState.Guest -> {
                            navController.navigate("guest_root") {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                        }

                        else -> {
                            navController.navigate(Screen.Login.route) {
                                popUpTo(Screen.Splash.route) { inclusive = true }
                            }
                        }
                    }
                }
            )
        }
        composable(Screen.Login.route) {
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = {
                    viewModel.clearUiState()
                    navController.navigate(Screen.Register.route)
                },
                onContinueAsGuest = {
                    viewModel.signInAsGuest()
                }
            )
            LaunchedEffect(authState) {
                if (authState is AuthState.Authenticated) {
                    val auth = authState as AuthState.Authenticated
                    if (auth.isAdmin) {
                        navController.navigate("admin_dashboard_root") {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    } else {
                        navController.navigate("user_home_root") {
                            popUpTo(Screen.Login.route) { inclusive = true }
                        }
                    }
                } else if (authState is AuthState.Guest) {
                    navController.navigate("guest_root") {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            }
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
        composable("user_home_root") {
            val auth = authState as? AuthState.Authenticated
            val email = auth?.email ?: "User"
            AuthenticatedNavGraph(
                email = email,
                authViewModel = viewModel
            )
        }
        composable("admin_dashboard_root") {
            val auth = authState as? AuthState.Authenticated
            val email = auth?.email ?: "Admin"
            AdminNavGraph(
                email = email,
                authViewModel = viewModel
            )
        }
        composable("guest_root") {
            GuestNavGraph(
                authViewModel = viewModel
            )
        }
    }
}

@Composable
fun GuestNavGraph(
    authViewModel: AuthViewModel
) {
    val navController = rememberNavController()
    val furnitureViewModel: FurnitureViewModel = viewModel()
    var showAuthPrompt by remember { mutableStateOf(false) }
    var restrictedFeatureName by remember { mutableStateOf("") }

    if (showAuthPrompt) {
        AlertDialog(
            onDismissRequest = { showAuthPrompt = false },
            title = {
                Text(
                    "Authentication Required",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            },
            text = { Text("To access $restrictedFeatureName and unlock personalized AI room design, please sign in or create an account.") },
            confirmButton = {
                Button(
                    onClick = {
                        showAuthPrompt = false
                        authViewModel.signOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text("Sign In")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAuthPrompt = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    NavHost(
        navController = navController,
        startDestination = "guest_home"
    ) {
        composable("guest_home") {
            UserHomeScreen(
                email = "Guest Visitor",
                authViewModel = authViewModel,
                furnitureViewModel = furnitureViewModel,
                onNavigateToCatalog = { navController.navigate("guest_catalog") },
                onNavigateToRoomConfig = {
                    restrictedFeatureName = "Room Planner & Design"
                    showAuthPrompt = true
                },
                onNavigateToChatbot = {
                    restrictedFeatureName = "AI Furniture Assistant"
                    showAuthPrompt = true
                },
                onNavigateToUploads = {
                    restrictedFeatureName = "Room Photograph Upload"
                    showAuthPrompt = true
                },
                onNavigateToSavedDesigns = {
                    restrictedFeatureName = "Saved Room Designs"
                    showAuthPrompt = true
                },
                onNavigateToProfile = {
                    restrictedFeatureName = "User Profile & Settings"
                    showAuthPrompt = true
                },
                onItemClick = { furnitureId ->
                    navController.navigate("guest_detail/$furnitureId")
                }
            )
        }
        composable("guest_catalog") {
            FurnitureCatalogueScreen(
                email = "Guest Visitor",
                viewModel = furnitureViewModel,
                authViewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onItemClick = { furnitureId ->
                    navController.navigate("guest_detail/$furnitureId")
                },
                onConfigureRoom = {
                    restrictedFeatureName = "Room Planner & Design"
                    showAuthPrompt = true
                }
            )
        }
        composable("guest_detail/{furnitureId}") { backStackEntry ->
            val furnitureId = backStackEntry.arguments?.getString("furnitureId")?.toIntOrNull() ?: 0
            FurnitureDetailScreen(
                furnitureId = furnitureId,
                viewModel = furnitureViewModel,
                onBack = { navController.popBackStack() },
                onNavigateTo3D = { id ->
                    navController.navigate("guest_viewer3d/$id")
                }
            )
        }
        composable("guest_viewer3d/{furnitureId}") { backStackEntry ->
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
                onNavigateToAdd = { navController.navigate("admin_form") },
                onNavigateToProfile = { navController.navigate("admin_profile") },
                onNavigateToNotifications = { navController.navigate("admin_notifications") }
            )
        }
        composable("admin_profile") {
            AdminProfileScreen(
                email = email,
                authViewModel = authViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable("admin_notifications") {
            AdminNotificationsScreen(
                onBack = { navController.popBackStack() }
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
                },
                onNavigateToSavedDesigns = {
                    navController.navigate("saved_designs")
                },
                onNavigateToProfile = {
                    navController.navigate("user_profile")
                },
                onItemClick = { furnitureId ->
                    navController.navigate("detail/$furnitureId")
                }
            )
        }
        composable("user_profile") {
            UserProfileScreen(
                email = email,
                authViewModel = authViewModel,
                onBack = { navController.popBackStack() },
                onNavigateToSavedDesigns = {
                    navController.navigate("saved_designs")
                }
            )
        }
        composable("user_uploads") {
            UserUploadsScreen(
                email = email,
                userId = userId,
                viewModel = userUploadsViewModel,
                onBack = { navController.popBackStack() },
                onNavigateToAnalysis = {
                    navController.navigate("room_analysis_confirmation")
                }
            )
        }
        composable("room_analysis_confirmation") {
            val analysis by userUploadsViewModel.analysisResult.collectAsState()
            val uploads by userUploadsViewModel.userUploads.collectAsState()
            val imageUrl =
                uploads.lastOrNull { it.imageType.equals("room", ignoreCase = true) }?.imageUrl
                    ?: ""
            if (analysis != null) {
                RoomAnalysisConfirmationScreen(
                    imageUrl = imageUrl,
                    analysis = analysis!!,
                    onBack = { navController.popBackStack() },
                    onProceedToRecommendations = {
                        roomConfigViewModel.updateRoomType(analysis!!.roomType)
                        roomConfigViewModel.updateInteriorStyle(analysis!!.estimatedStyle)
                        navController.navigate("room_config")
                    }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Button(onClick = { navController.popBackStack() }) {
                        Text("No analysis results found. Go Back")
                    }
                }
            }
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
                userId = userId,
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
            val savedDesignViewModel: SavedDesignViewModel = viewModel()
            RoomVisualisationScreen(
                viewModel = roomLayoutViewModel,
                savedDesignViewModel = savedDesignViewModel,
                userId = userId,
                onBack = { navController.popBackStack() },
                onNavigateTo3DModel = { id ->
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
        composable("saved_designs") {
            val savedDesignViewModel: SavedDesignViewModel = viewModel()
            SavedDesignsScreen(
                userId = userId,
                viewModel = savedDesignViewModel,
                onBack = { navController.popBackStack() },
                onOpenDesign = { design ->
                    roomConfigViewModel.updateRoomType(design.roomType)
                    roomConfigViewModel.updateRoomName(design.designName)
                    roomConfigViewModel.updateRoomShape(design.roomShape)
                    roomConfigViewModel.updateLengthCm(design.lengthCm)
                    roomConfigViewModel.updateWidthCm(design.widthCm)
                    roomConfigViewModel.updateInteriorStyle(design.preferredStyle)
                    roomConfigViewModel.updateBudgetPkr(design.budgetPkr)
                    navController.navigate("room_summary")
                }
            )
        }
    }
}
