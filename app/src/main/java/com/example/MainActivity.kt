package com.hasib.guide

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.hasib.guide.data.MainTab
import com.hasib.guide.databinding.ActivityMainBinding
import com.hasib.guide.ui.MainViewModel
import com.hasib.guide.ui.UiMessage
import com.hasib.guide.ui.fragments.CategorySubjectsFragment
import com.hasib.guide.ui.fragments.HomeFragment
import com.hasib.guide.ui.fragments.NotesFragment
import com.hasib.guide.ui.fragments.OfflineFragment
import com.hasib.guide.ui.fragments.SettingsFragment
import com.hasib.guide.ui.fragments.SubjectDetailFragment
import com.google.android.material.navigation.NavigationBarView
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()
    private var suppressNavSelection = false
    private var currentRouteKey: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        applyWindowInsets()
        setupNavigation()
        setupBackPress()
        observeState()
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.mainRoot) { _, insets ->
            val sysBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.fragmentContainer.updatePadding(
                top = sysBars.top,
                left = if (binding.navigationRail != null) 0 else sysBars.left,
                right = sysBars.right
            )
            binding.bottomNavigation?.updatePadding(bottom = sysBars.bottom)
            binding.navigationRail?.updatePadding(
                top = sysBars.top,
                bottom = sysBars.bottom,
                left = sysBars.left
            )
            insets
        }
    }

    private fun setupNavigation() {
        val navView: NavigationBarView? = binding.bottomNavigation ?: binding.navigationRail
        navView?.setOnItemSelectedListener { item ->
            if (suppressNavSelection) return@setOnItemSelectedListener true
            val tab = when (item.itemId) {
                R.id.nav_offline -> MainTab.OFFLINE
                R.id.nav_notes -> MainTab.NOTES
                R.id.nav_settings -> MainTab.SETTINGS
                else -> MainTab.HOME
            }
            if (tab == MainTab.HOME) {
                val state = viewModel.uiState.value
                when {
                    state.selectedSubject != null || state.selectedCategory != null ->
                        viewModel.closeCategory()
                    else -> viewModel.selectTab(MainTab.HOME)
                }
            } else {
                viewModel.selectTab(tab)
            }
            true
        }
    }

    private lateinit var backCallback: OnBackPressedCallback

    private fun setupBackPress() {
        backCallback = object : OnBackPressedCallback(false) {
            override fun handleOnBackPressed() {
                val state = viewModel.uiState.value
                when {
                    state.selectedSubject != null -> viewModel.closeSubject()
                    state.selectedCategory != null -> viewModel.closeCategory()
                    state.activeTab != MainTab.HOME -> viewModel.selectTab(MainTab.HOME)
                    else -> finish()
                }
            }
        }
        onBackPressedDispatcher.addCallback(this, backCallback)
    }

    private fun observeState() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { state ->
                        backCallback.isEnabled = state.selectedSubject != null ||
                            state.selectedCategory != null ||
                            state.activeTab != MainTab.HOME

                        val navId = when (state.activeTab) {
                            MainTab.HOME -> R.id.nav_home
                            MainTab.OFFLINE -> R.id.nav_offline
                            MainTab.NOTES -> R.id.nav_notes
                            MainTab.SETTINGS -> R.id.nav_settings
                        }
                        val navView: NavigationBarView? =
                            binding.bottomNavigation ?: binding.navigationRail
                        if (navView != null && navView.selectedItemId != navId) {
                            suppressNavSelection = true
                            navView.selectedItemId = navId
                            suppressNavSelection = false
                        }

                        // Hide bottom bar inside subject detail to maximize PDF list space
                        val showBottom = state.selectedSubject == null
                        binding.bottomNavigation?.visibility =
                            if (showBottom) View.VISIBLE else View.GONE

                        val routeKey = when {
                            state.activeTab == MainTab.HOME && state.selectedSubject != null -> "subject"
                            state.activeTab == MainTab.HOME && state.selectedCategory != null -> "category"
                            else -> state.activeTab.name
                        }
                        if (currentRouteKey != routeKey) {
                            currentRouteKey = routeKey
                            swapFragment(routeKey)
                        }
                    }
                }
                launch {
                    viewModel.messages.collect { message ->
                        val text = when (message) {
                            is UiMessage.Plain -> message.text
                            is UiMessage.Res -> getString(message.resId, *message.args.toTypedArray())
                        }
                        Toast.makeText(this@MainActivity, text, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun swapFragment(routeKey: String) {
        val existing = supportFragmentManager.findFragmentByTag(routeKey)
        val fragment: Fragment = existing ?: when (routeKey) {
            "subject" -> SubjectDetailFragment()
            "category" -> CategorySubjectsFragment()
            MainTab.OFFLINE.name -> OfflineFragment()
            MainTab.NOTES.name -> NotesFragment()
            MainTab.SETTINGS.name -> SettingsFragment()
            else -> HomeFragment()
        }
        supportFragmentManager.beginTransaction()
            .setCustomAnimations(android.R.anim.fade_in, android.R.anim.fade_out)
            .replace(R.id.fragmentContainer, fragment, routeKey)
            .commit()
    }
}
