package vn.com.trantiendat.portal

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import vn.com.trantiendat.portal.data.model.PortalUser
import vn.com.trantiendat.portal.ui.screens.LoginScreen
import vn.com.trantiendat.portal.ui.screens.MainPortalScreen
import vn.com.trantiendat.portal.ui.theme.TtdPortalTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as TtdApplication

        setContent {
            TtdPortalTheme {
                Surface {
                    var loggedInUser by remember {
                        mutableStateOf<PortalUser?>(
                            if (app.sessionManager.isLoggedIn) {
                                PortalUser(email = app.sessionManager.savedEmail)
                            } else null
                        )
                    }

                    if (loggedInUser == null) {
                        LoginScreen(
                            sessionManager = app.sessionManager,
                            repository = app.repository,
                            onLoginSuccess = { user ->
                                loggedInUser = user
                            }
                        )
                    } else {
                        MainPortalScreen(
                            initialUser = loggedInUser!!,
                            sessionManager = app.sessionManager,
                            repository = app.repository,
                            onLogout = { loggedInUser = null }
                        )
                    }
                }
            }
        }
    }
}
