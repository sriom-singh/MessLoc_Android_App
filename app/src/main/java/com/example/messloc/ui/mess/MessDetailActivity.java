
package com.example.messloc.ui.mess;

import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.messloc.R;
import com.example.messloc.data.model.Mess;
import com.example.messloc.data.model.menu.DailyMenu;
import com.example.messloc.data.model.menu.MenuItem;
import com.example.messloc.data.model.subscription.Subscription;
import com.example.messloc.ui.mess.adapter.DailyMealAdapter;
import com.example.messloc.viewmodel.MenuViewModel;
import com.example.messloc.viewmodel.SubscriptionViewModel;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.tabs.TabLayout;

import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase;
import org.osmdroid.tileprovider.tilesource.XYTileSource;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MessDetailActivity extends AppCompatActivity {

    private static final int COLOR_VEG = Color.parseColor("#2E7D32");
    private static final int COLOR_NON_VEG = Color.parseColor("#C62828");

    // Reuse the same tile source used by PickLocationActivity.
    private static final OnlineTileSourceBase OSM_FRANCE_MIRROR =
            new XYTileSource(
                    "OSM_France",
                    0, 19, 256, ".png",
                    new String[]{
                            "https://a.tile.openstreetmap.fr/osmfr/",
                            "https://b.tile.openstreetmap.fr/osmfr/",
                            "https://c.tile.openstreetmap.fr/osmfr/"
                    }
            );

    // Menu
    private MenuViewModel menuViewModel;
    private TextView tvPublicMenuWeekRange;
    private TextView tvPublicMenuEmpty;
    private TabLayout tabPublicMenuDays;
    private RecyclerView rvPublicDailyMenu;
    private ProgressBar progressPublicMenu;
    private DailyMealAdapter publicMealAdapter;

    private final List<DailyMenu> publicWeeklyMenus = new ArrayList<>();

    private LocalDate publicWeekStart;
    private LocalDate publicSelectedDate;

    // Subscription
    private SubscriptionViewModel subscriptionViewModel;
    private String messId;

    // Mess details
    private Mess currentMess;
    private MaterialToolbar toolbar;

    private TextView tvMessName;
    private TextView tvFoodType;
    private TextView tvRating;
    private TextView tvMessPrice;
    private TextView tvBottomPrice;
    private TextView tvMessAddress;
    private TextView tvMessTimings;
    private TextView tvMessDescription;

    private ImageView ivVegMark;
    private ImageView ivMessImage;

    private LinearLayout layoutFacilities;
    private View cardFacilities;
    private MaterialButton btnSubscribe;

    // Map
    private MapView mapMessLocation;
    private TextView tvMapAddress;
    private MaterialButton btnGetDirections;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_mess_detail);

        initViews();
        initPublicMenuViews();
        initMapViews();

        toolbar.setNavigationOnClickListener(v -> finish());

        // Receive Mess object
        Mess mess;

        if (android.os.Build.VERSION.SDK_INT >=
                android.os.Build.VERSION_CODES.TIRAMISU) {

            mess = getIntent().getSerializableExtra(
                    "mess_data",
                    Mess.class
            );

        } else {
            mess = (Mess) getIntent().getSerializableExtra("mess_data");
        }

        if (mess != null) {

            currentMess = mess;

            bindMessDetails(mess);

            setupMessLocationMap();

            messId = mess.getId();

            if (messId != null && !messId.trim().isEmpty()) {
                setupSubscriptionViewModel();
                setupPublicMenuViewModel();

                publicWeekStart = LocalDate.now()
                        .with(DayOfWeek.MONDAY);

                publicSelectedDate = publicWeekStart;

                menuViewModel.loadPublicWeeklyMenu(
                        messId,
                        publicWeekStart.toString()
                );
            }

        } else {
            Toast.makeText(
                    this,
                    "Unable to load mess details.",
                    Toast.LENGTH_SHORT
            ).show();

            finish();
            return;
        }

        btnSubscribe.setOnClickListener(v -> {

            if (messId == null || messId.trim().isEmpty()) {
                Toast.makeText(
                        this,
                        "Invalid mess. Please try again.",
                        Toast.LENGTH_SHORT
                ).show();
                return;
            }

            subscriptionViewModel.createSubscription(
                    messId,
                    "monthly"
            );
        });

        btnGetDirections.setOnClickListener(v -> openGoogleMapsDirections());

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.mess_detail),
                (v, insets) -> {

                    Insets systemBars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );

                    v.setPadding(
                            systemBars.left,
                            systemBars.top,
                            systemBars.right,
                            0
                    );

                    return insets;
                }
        );
    }

    // --------------------------------------------------
    // MAP
    // --------------------------------------------------

    private void initMapViews() {
        mapMessLocation = findViewById(R.id.mapMessLocation);
        tvMapAddress = findViewById(R.id.tvMapAddress);
        btnGetDirections = findViewById(R.id.btnGetDirections);
    }

    private void setupMessLocationMap() {

        if (currentMess == null || mapMessLocation == null) {
            return;
        }

        double latitude = currentMess.getLatitude();
        double longitude = currentMess.getLongitude();

        // Validate coordinates
        if (latitude == 0 || longitude == 0
                || latitude < -90 || latitude > 90
                || longitude < -180 || longitude > 180) {

            mapMessLocation.setVisibility(View.GONE);
            btnGetDirections.setEnabled(false);

            tvMapAddress.setText(
                    "Location coordinates are not available."
            );

            return;
        }

        mapMessLocation.setTileSource(OSM_FRANCE_MIRROR);
        mapMessLocation.setMultiTouchControls(true);
        mapMessLocation.setBuiltInZoomControls(true);

        GeoPoint messPoint = new GeoPoint(latitude, longitude);

        mapMessLocation.getController().setZoom(16.0);
        mapMessLocation.getController().setCenter(messPoint);

        Marker messMarker = new Marker(mapMessLocation);

        messMarker.setPosition(messPoint);
        messMarker.setAnchor(
                Marker.ANCHOR_CENTER,
                Marker.ANCHOR_BOTTOM
        );

        messMarker.setTitle(currentMess.getName());
        messMarker.setSnippet(currentMess.getAddress());

        mapMessLocation.getOverlays().add(messMarker);

        mapMessLocation.invalidate();

        String address = currentMess.getAddress();

        if (address == null || address.trim().isEmpty()) {
            address = "Mess location";
        }

        tvMapAddress.setText(address);
    }

    private void openGoogleMapsDirections() {

        if (currentMess == null) {
            return;
        }

        double latitude = currentMess.getLatitude();
        double longitude = currentMess.getLongitude();

        if (latitude == 0 || longitude == 0
                || latitude < -90 || latitude > 90
                || longitude < -180 || longitude > 180) {

            Toast.makeText(
                    this,
                    "Mess location is unavailable.",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Uri navigationUri = Uri.parse(
                "google.navigation:q=" + latitude + "," + longitude
        );

        Intent navigationIntent = new Intent(
                Intent.ACTION_VIEW,
                navigationUri
        );

        navigationIntent.setPackage("com.google.android.apps.maps");

        try {
            startActivity(navigationIntent);

        } catch (android.content.ActivityNotFoundException e) {

            Uri webUri = Uri.parse(
                    "https://www.google.com/maps/dir/?api=1&destination="
                            + latitude + "," + longitude
            );

            startActivity(new Intent(Intent.ACTION_VIEW, webUri));
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (mapMessLocation != null) {
            mapMessLocation.onResume();
        }
    }

    @Override
    protected void onPause() {
        if (mapMessLocation != null) {
            mapMessLocation.onPause();
        }

        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (mapMessLocation != null) {
            mapMessLocation.onDetach();
        }

        super.onDestroy();
    }

    // --------------------------------------------------
    // SUBSCRIPTION
    // --------------------------------------------------

    private void setupSubscriptionViewModel() {

        subscriptionViewModel = new ViewModelProvider(this)
                .get(SubscriptionViewModel.class);

        subscriptionViewModel.getLoading().observe(this, loading -> {

            boolean isLoading = Boolean.TRUE.equals(loading);

            btnSubscribe.setEnabled(!isLoading);

            btnSubscribe.setText(
                    isLoading ? "Subscribing..." : "Subscribe Now"
            );
        });

        subscriptionViewModel.getError().observe(this, error -> {

            if (error != null && !error.trim().isEmpty()) {

                Toast.makeText(
                        this,
                        error,
                        Toast.LENGTH_LONG
                ).show();
            }
        });

        subscriptionViewModel.getSelectedSubscription().observe(
                this,
                subscription -> {

                    if (subscription == null) return;

                    btnSubscribe.setText("Subscribed");
                    btnSubscribe.setEnabled(false);

                    Toast.makeText(
                            this,
                            "Successfully subscribed to "
                                    + subscription.getMessName(),
                            Toast.LENGTH_LONG
                    ).show();
                }
        );
    }

    // --------------------------------------------------
    // PUBLIC WEEKLY MENU
    // --------------------------------------------------

    private void setupPublicMenuViewModel() {

        menuViewModel = new ViewModelProvider(this)
                .get(MenuViewModel.class);

        menuViewModel.getLoading().observe(this, loading -> {

            progressPublicMenu.setVisibility(
                    Boolean.TRUE.equals(loading)
                            ? View.VISIBLE
                            : View.GONE
            );
        });

        menuViewModel.getWeeklyMenu().observe(this, response -> {

            if (response == null) return;

            publicWeeklyMenus.clear();

            if (response.getMenus() != null) {
                publicWeeklyMenus.addAll(response.getMenus());
            }

            tvPublicMenuWeekRange.setText(
                    response.getStartDate() + "  —  "
                            + response.getEndDate()
            );

            setupPublicMenuTabs();
        });

        menuViewModel.getError().observe(this, error -> {

            if (error != null && !error.trim().isEmpty()) {
                Toast.makeText(
                        this,
                        error,
                        Toast.LENGTH_SHORT
                ).show();
            }
        });
    }

    private void setupPublicMenuTabs() {

        tabPublicMenuDays.removeAllTabs();

        DateTimeFormatter dayFormatter =
                DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH);

        for (int i = 0; i < 7; i++) {

            LocalDate date = publicWeekStart.plusDays(i);

            String tabTitle = date.format(dayFormatter)
                    + "\n" + date.getDayOfMonth();

            TabLayout.Tab tab = tabPublicMenuDays.newTab()
                    .setText(tabTitle);

            tabPublicMenuDays.addTab(tab, false);
        }

        tabPublicMenuDays.addOnTabSelectedListener(
                new TabLayout.OnTabSelectedListener() {

                    @Override
                    public void onTabSelected(TabLayout.Tab tab) {

                        publicSelectedDate =
                                publicWeekStart.plusDays(tab.getPosition());

                        displayPublicSelectedDayMenu();
                    }

                    @Override
                    public void onTabUnselected(TabLayout.Tab tab) {
                    }

                    @Override
                    public void onTabReselected(TabLayout.Tab tab) {

                        publicSelectedDate =
                                publicWeekStart.plusDays(tab.getPosition());

                        displayPublicSelectedDayMenu();
                    }
                }
        );

        tabPublicMenuDays.selectTab(tabPublicMenuDays.getTabAt(0));
    }

    private void displayPublicSelectedDayMenu() {

        DailyMenu selectedMenu = null;

        for (DailyMenu menu : publicWeeklyMenus) {

            if (menu.getMenuDate() != null
                    && menu.getMenuDate().equals(
                    publicSelectedDate.toString()
            )) {

                selectedMenu = menu;
                break;
            }
        }

        List<DailyMealAdapter.MealSection> sections =
                new ArrayList<>();

        if (selectedMenu != null) {

            addPublicMealSection(
                    sections,
                    "Breakfast",
                    "🌅",
                    selectedMenu.getBreakfast()
            );

            addPublicMealSection(
                    sections,
                    "Lunch",
                    "🍛",
                    selectedMenu.getLunch()
            );

            addPublicMealSection(
                    sections,
                    "Dinner",
                    "🌙",
                    selectedMenu.getDinner()
            );
        }

        publicMealAdapter.setMeals(sections);

        boolean hasMenu = !sections.isEmpty();

        rvPublicDailyMenu.setVisibility(
                hasMenu ? View.VISIBLE : View.GONE
        );

        tvPublicMenuEmpty.setVisibility(
                hasMenu ? View.GONE : View.VISIBLE
        );
    }

    private void addPublicMealSection(
            List<DailyMealAdapter.MealSection> sections,
            String name,
            String icon,
            List<MenuItem> items
    ) {

        if (items != null && !items.isEmpty()) {

            sections.add(
                    new DailyMealAdapter.MealSection(
                            name,
                            icon,
                            items
                    )
            );
        }
    }

    // --------------------------------------------------
    // INITIALIZE VIEWS
    // --------------------------------------------------

    private void initViews() {

        toolbar = findViewById(R.id.toolbarMessDetail);

        tvMessName = findViewById(R.id.tvMessName);
        tvFoodType = findViewById(R.id.tvFoodType);
        tvRating = findViewById(R.id.tvRating);
        tvMessPrice = findViewById(R.id.tvMessPrice);
        tvBottomPrice = findViewById(R.id.tvBottomPrice);

        tvMessAddress = findViewById(R.id.tvMessAddress);
        tvMessTimings = findViewById(R.id.tvMessTimings);
        tvMessDescription = findViewById(R.id.tvMessDescription);

        ivVegMark = findViewById(R.id.ivVegMark);
        ivMessImage = findViewById(R.id.ivMessImage);

        layoutFacilities = findViewById(R.id.layoutFacilities);
        cardFacilities = findViewById(R.id.cardFacilities);

        btnSubscribe = findViewById(R.id.btnSubscribe);
    }

    private void initPublicMenuViews() {

        tvPublicMenuWeekRange =
                findViewById(R.id.tvPublicMenuWeekRange);

        tvPublicMenuEmpty =
                findViewById(R.id.tvPublicMenuEmpty);

        tabPublicMenuDays =
                findViewById(R.id.tabPublicMenuDays);

        rvPublicDailyMenu =
                findViewById(R.id.rvPublicDailyMenu);

        progressPublicMenu =
                findViewById(R.id.progressPublicMenu);

        publicMealAdapter = new DailyMealAdapter();

        rvPublicDailyMenu.setLayoutManager(
                new LinearLayoutManager(this)
        );

        rvPublicDailyMenu.setAdapter(publicMealAdapter);
        rvPublicDailyMenu.setNestedScrollingEnabled(false);
    }

    // --------------------------------------------------
    // BIND MESS DETAILS
    // --------------------------------------------------

    private void bindMessDetails(Mess mess) {

        toolbar.setTitle(mess.getName());
        tvMessName.setText(mess.getName());

        // Food Type
        boolean isVeg = "VEG".equalsIgnoreCase(mess.getFoodType());

        int typeColor = isVeg ? COLOR_VEG : COLOR_NON_VEG;

        tvFoodType.setText(isVeg ? "Veg" : "Non-Veg");
        tvFoodType.setTextColor(typeColor);
        ivVegMark.setColorFilter(typeColor);

        // Rating
        tvRating.setText(
                String.format(
                        Locale.getDefault(),
                        "%.1f (%d+)",
                        mess.getRating(),
                        mess.getReviewCount()
                )
        );

        // Price
        String priceFormatted = String.format(
                Locale.getDefault(),
                "₹%,.0f / month",
                mess.getMonthlyPrice()
        );

        String bottomPriceFormatted = String.format(
                Locale.getDefault(),
                "₹%,.0f/mo",
                mess.getMonthlyPrice()
        );

        tvMessPrice.setText(priceFormatted);
        tvBottomPrice.setText(bottomPriceFormatted);

        // Address
        String fullAddress = mess.getAddress();

        if (mess.getCity() != null && !mess.getCity().isEmpty()) {
            fullAddress += ", " + mess.getCity();
        }

        tvMessAddress.setText(fullAddress);

        // Timings
        tvMessTimings.setText(
                formatTime(mess.getOpeningTime())
                        + " – "
                        + formatTime(mess.getClosingTime())
        );

        // Description
        String description = mess.getDescription();

        if (description != null && !description.trim().isEmpty()) {
            tvMessDescription.setText(description);
        } else {
            tvMessDescription.setText(
                    "No description provided for this mess."
            );
        }

        // Facilities
        layoutFacilities.removeAllViews();

        List<String> facilities = mess.getFacilities();

        if (facilities != null && !facilities.isEmpty()) {

            cardFacilities.setVisibility(View.VISIBLE);

            LayoutInflater inflater = LayoutInflater.from(this);

            for (String facility : facilities) {

                TextView chip = (TextView) inflater.inflate(
                        R.layout.item_facility_chip,
                        layoutFacilities,
                        false
                );

                chip.setText(facility);
                layoutFacilities.addView(chip);
            }

        } else {
            cardFacilities.setVisibility(View.GONE);
        }
    }

    // --------------------------------------------------
    // TIME FORMATTER
    // --------------------------------------------------

    private static String formatTime(@Nullable String time24) {

        if (time24 == null || !time24.contains(":")) {
            return time24 == null ? "--" : time24;
        }

        try {

            String[] parts = time24.split(":");

            int hour = Integer.parseInt(parts[0].trim());
            int minute = Integer.parseInt(parts[1].trim());

            String amPm = hour >= 12 ? "PM" : "AM";

            int hour12 = hour % 12;

            if (hour12 == 0) {
                hour12 = 12;
            }

            return String.format(
                    Locale.getDefault(),
                    "%d:%02d %s",
                    hour12,
                    minute,
                    amPm
            );

        } catch (NumberFormatException e) {
            return time24;
        }
    }
}
