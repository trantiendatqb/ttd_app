package vn.com.trantiendat.portal

import android.app.Application
import vn.com.trantiendat.portal.data.network.SessionManager
import vn.com.trantiendat.portal.data.repository.PortalRepository

class TtdApplication : Application() {
    lateinit var sessionManager: SessionManager
        private set
    lateinit var repository: PortalRepository
        private set

    override fun onCreate() {
        super.onCreate()
        sessionManager = SessionManager(this)
        repository = PortalRepository(sessionManager)
    }
}
