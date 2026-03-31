package fragments

import android.os.Bundle
import android.view.View
import android.widget.ProgressBar
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.kite.NotificationAdapter
import com.example.kite.R

class MailFragment : Fragment(R.layout.fragment_mail) {

    private lateinit var rvNotifications: RecyclerView
    private lateinit var tvEmptyMail: TextView
    private lateinit var progressBar: ProgressBar

    // Connect to the shared MainViewModel
    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: NotificationAdapter

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Initialize views
        rvNotifications = view.findViewById(R.id.rvNotifications)
        tvEmptyMail = view.findViewById(R.id.tvEmptyMail)
        progressBar = view.findViewById(R.id.mailProgressBar)

        rvNotifications.layoutManager = LinearLayoutManager(requireContext())

        adapter = NotificationAdapter(emptyList()) {
            viewModel.markAllNotificationsAsRead()
        }
        rvNotifications.adapter = adapter

        setupObservers()

        // 🔥 THE FIX: Only fetch notifications if we don't already have them!
        // This stops the infinite loading loop when you switch tabs.
        if (viewModel.notifications.value == null) {
            viewModel.loadNotifications()
        }
    }

    private fun setupObservers() {
        // 1. Observe the Loading State
        viewModel.isLoadingNotifications.observe(viewLifecycleOwner) { isLoading ->
            if (isLoading) {
                progressBar.visibility = View.VISIBLE
                rvNotifications.visibility = View.GONE
                tvEmptyMail.visibility = View.GONE
            } else {
                progressBar.visibility = View.GONE

                val currentNotifications = viewModel.notifications.value ?: emptyList()
                if (currentNotifications.isEmpty()) {
                    tvEmptyMail.visibility = View.VISIBLE
                    rvNotifications.visibility = View.GONE
                } else {
                    tvEmptyMail.visibility = View.GONE
                    rvNotifications.visibility = View.VISIBLE
                }
            }
        }

        // 2. Observe the Notifications Data
        viewModel.notifications.observe(viewLifecycleOwner) { notificationsList ->
            adapter.updateData(notificationsList)

            // Don't mess with visibility if it's still actively loading
            if (viewModel.isLoadingNotifications.value == true) return@observe

            if (notificationsList.isEmpty()) {
                tvEmptyMail.visibility = View.VISIBLE
                rvNotifications.visibility = View.GONE
            } else {
                tvEmptyMail.visibility = View.GONE
                rvNotifications.visibility = View.VISIBLE
            }
        }
    }
}