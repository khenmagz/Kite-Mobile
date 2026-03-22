package fragments

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import com.example.kite.databinding.FragmentAdminDashboardBinding
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query

class AdminDashboardFragment : Fragment() {

    private var _binding: FragmentAdminDashboardBinding? = null
    private val binding get() = _binding!!

    private val db = FirebaseFirestore.getInstance()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupChartAppearance()
        loadDashboardMetrics()
        loadChartData() // Filters removed, just load everything
    }

    private fun setupChartAppearance() {
        val chart = binding.barChart
        chart.description.isEnabled = false
        chart.setDrawGridBackground(false)
        chart.setDrawBorders(false)
        chart.legend.isEnabled = false
        chart.setPinchZoom(false)

        // ALLOW SCROLLING!
        chart.setScaleEnabled(true)
        chart.isDragEnabled = true

        val xAxis = chart.xAxis
        xAxis.position = XAxis.XAxisPosition.BOTTOM
        xAxis.setDrawGridLines(false)
        xAxis.setDrawAxisLine(false)
        xAxis.granularity = 1f
        xAxis.textSize = 10f

        val leftAxis = chart.axisLeft
        leftAxis.setDrawGridLines(true)
        leftAxis.gridColor = Color.parseColor("#E5E7EB")
        leftAxis.setDrawAxisLine(false)
        leftAxis.axisMinimum = 0f

        chart.axisRight.isEnabled = false
    }

    private fun loadDashboardMetrics() {
        val usersRef = db.collection("users")

        // 1. Get Total Students efficiently using Aggregate Count
        // (Costs approx. 1 read per 1000 users instead of reading every document!)
        usersRef.whereNotEqualTo("role", "admin")
            .count()
            .get(com.google.firebase.firestore.AggregateSource.SERVER)
            .addOnSuccessListener { snapshot ->
                binding.tvTotalStudents.text = snapshot.count.toString()
            }
            .addOnFailureListener { Log.e("AdminDash", "Error counting users", it) }

        // 2. Get the most recent enrollments (Costs exactly up to 5 reads total)
        // We sort by newest first, grab the top 5, filter out admins, and take the top 3.
        usersRef.orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(5)
            .get()
            .addOnSuccessListener { snapshot ->
                binding.containerRecentEnrollments.removeAllViews()

                // Filter out admins locally from the tiny list of 5, then take exactly 3
                val recentUsers = snapshot.documents
                    .filter { it.getString("role") != "admin" }
                    .take(3)

                for (user in recentUsers) {
                    val name = user.getString("displayName") ?: "Student"
                    val course = user.getString("educationLevel") ?: "Beginner"

                    // --- THE BULLETPROOF DATE FIX ---
                    val shortDate = try {
                        val timestamp = user.getTimestamp("createdAt")
                        if (timestamp != null) {
                            val sdf = java.text.SimpleDateFormat("MMM d", java.util.Locale.getDefault())
                            sdf.format(timestamp.toDate())
                        } else {
                            val dateString = user.getString("createdAt") ?: "Recent"
                            if (dateString.contains(",")) dateString.substringBefore(",") else dateString
                        }
                    } catch (e: Exception) {
                        Log.e("AdminDash", "Date parsing error for user ${user.id}", e)
                        "Recent"
                    }

                    addRecentEnrollmentRow(name, course, shortDate)
                }
            }
            .addOnFailureListener { Log.e("AdminDash", "Error loading recent users", it) }

        // 3. Get Total Courses
        db.collectionGroup("careers").get()
            .addOnSuccessListener { snapshot ->
                binding.tvTotalCourses.text = snapshot.size().toString()
            }
            .addOnFailureListener { Log.e("AdminDash", "Error loading courses", it) }
    }

    private fun loadChartData() {
        // Query ALL careers, removed the .limit(5)
        db.collectionGroup("careers")
            .orderBy("enrollmentCount", Query.Direction.DESCENDING)
            .get()
            .addOnSuccessListener { snapshot ->
                val entries = ArrayList<BarEntry>()
                val labels = ArrayList<String>()

                snapshot.documents.forEachIndexed { index, document ->
                    val count = document.getLong("enrollmentCount") ?: 0L
                    var name = document.getString("title") ?: document.id
                    if (name.length > 10) name = name.substring(0, 8) + ".."

                    entries.add(BarEntry(index.toFloat(), count.toFloat()))
                    labels.add(name)
                }

                binding.barChart.xAxis.valueFormatter = IndexAxisValueFormatter(labels)

                val dataSet = BarDataSet(entries, "Views")
                dataSet.color = Color.parseColor("#48CDB4")
                dataSet.valueTextSize = 12f

                val barData = BarData(dataSet)
                barData.barWidth = 0.5f
                binding.barChart.data = barData

                // Magic formula to make it horizontally scrollable if there are many courses
                binding.barChart.setVisibleXRangeMaximum(4f)
                binding.barChart.moveViewToX(0f)

                binding.barChart.animateY(800)
                binding.barChart.invalidate()
            }
            .addOnFailureListener { e ->
                Log.e("AdminDash", "Chart error. Make sure Firebase Index is built!", e)
            }
    }

    // This dynamically creates the rows for the Recent Enrollments table
    private fun addRecentEnrollmentRow(name: String, course: String, date: String) {
        val row = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 16, 0, 16)
        }

        val tvName = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            text = name
            textSize = 12f
            setTextColor(Color.parseColor("#111111"))
        }

        val tvCourse = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            text = course
            textSize = 12f
            setTextColor(Color.parseColor("#6B7280"))
        }

        val tvDate = TextView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            text = date
            textSize = 12f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#111111"))
        }

        row.addView(tvName)
        row.addView(tvCourse)
        row.addView(tvDate)

        binding.containerRecentEnrollments.addView(row)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}