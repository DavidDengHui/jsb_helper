package com.ddh.jsbHelper;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Menu;
import android.view.MenuItem;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.badge.BadgeDrawable;

import org.json.JSONObject;

/** 主容器：头条 / 统计 / 我的三个页面，登录态广播、解锁保护与后台保活。 */
public class MainActivity extends AppCompatActivity {
    public interface Refreshable { void onShown(); }

    private MaterialToolbar toolbar;
    private BottomNavigationView bottomNav;
    private String currentTag = "tasks";
    private String lastSess = "";
    private boolean lockPassed = false, lockPending = false, receiverOn = false;
    private final Handler keepAlive = new Handler(Looper.getMainLooper());
    private ActivityResultLauncher<Intent> lockLauncher;

    private final Runnable ping = new Runnable() {
        @Override public void run() {
            if (!Prefs.token(MainActivity.this).isEmpty())
                Api.silentPost(MainActivity.this, "integralController/wapreq/myIntegralRankInfo", new JSONObject(), null);
            keepAlive.postDelayed(this, 420000);
        }
    };

    private final BroadcastReceiver receiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) return;
            switch (intent.getAction()) {
                case App.ACTION_LOGOUT:
                    keepAlive.removeCallbacksAndMessages(null);
                    startActivity(new Intent(MainActivity.this, LoginActivity.class));
                    finish();
                    break;
                case App.ACTION_LOGIN:
                    lockPassed = true;
                    reloadAll();
                    break;
                case App.ACTION_REFRESH:
                    refreshTab("tasks");
                    refreshTab("stats");
                    break;
            }
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Demo.enabled = BuildConfig.DEBUG && getIntent().getBooleanExtra("demo", false);
        if (!Demo.enabled && Prefs.token(this).isEmpty()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);
        lastSess = Prefs.sessKey(this);
        toolbar = findViewById(R.id.toolbar);
        bottomNav = findViewById(R.id.bottomNav);
        setSupportActionBar(toolbar);
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(bottomNav, (v, insets) -> {
            androidx.core.graphics.Insets bars = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.systemBars());
            v.setPadding(v.getPaddingLeft(), v.getPaddingTop(), v.getPaddingRight(), bars.bottom);
            return insets;
        });
        lockLauncher = registerForActivityResult(new ActivityResultContracts.StartActivityForResult(), result -> {
            lockPending = false;
            if (result.getResultCode() == RESULT_OK) lockPassed = true;
            else {
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            }
        });
        bottomNav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_tasks) showTab("tasks");
            else if (id == R.id.nav_stats) showTab("stats");
            else showTab("me");
            return true;
        });
        showTab("tasks");
    }

    private void showTab(String tag) {
        currentTag = tag;
        FragmentManager fm = getSupportFragmentManager();
        var tx = fm.beginTransaction();
        for (Fragment f : fm.getFragments()) if (f != null && f.isAdded()) tx.hide(f);
        Fragment f = fm.findFragmentByTag(tag);
        if (f == null) {
            if ("tasks".equals(tag)) f = new TasksFragment();
            else if ("stats".equals(tag)) f = new StatsFragment();
            else f = new MeFragment();
            tx.add(R.id.container, f, tag);
        } else {
            tx.show(f);
        }
        tx.commitNowAllowingStateLoss();
        for (Fragment x : fm.getFragments()) if (x != null) x.setMenuVisibility(tag.equals(x.getTag()));
        String title = "tasks".equals(tag) ? "头条" : "stats".equals(tag) ? "统计" : "我的";
        if (getSupportActionBar() != null) getSupportActionBar().setTitle(title); else toolbar.setTitle(title);

        if (f instanceof Refreshable) ((Refreshable) f).onShown();
        invalidateOptionsMenu();
    }

    private void reloadAll() {
        FragmentManager fm = getSupportFragmentManager();
        for (Fragment f : fm.getFragments()) {
            if (f instanceof Refreshable) ((Refreshable) f).onShown();
        }
        invalidateOptionsMenu();
    }

    public void refreshTab(String tag) {
        Fragment f = getSupportFragmentManager().findFragmentByTag(tag);
        if (f instanceof Refreshable) ((Refreshable) f).onShown();
    }

    public void updateDueBadge(int n) {
        if (bottomNav == null) return;
        if (n > 0) {
            BadgeDrawable b = bottomNav.getOrCreateBadge(R.id.nav_tasks);
            b.setNumber(n);
            b.setBackgroundColor(Ui.color(this, R.color.red));
        } else {
            bottomNav.removeBadge(R.id.nav_tasks);
        }
    }

    public void openFixHistory() {
        new FixHistorySheet().show(getSupportFragmentManager(), "fix");
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        Fragment f = getSupportFragmentManager().findFragmentByTag(currentTag);
        if (f != null && f.onOptionsItemSelected(item)) return true;
        return super.onOptionsItemSelected(item);
    }

    @Override protected void onStart() {
        super.onStart();
        if (Demo.enabled) return;
        if (Prefs.token(this).isEmpty()) return;
        String skNow = Prefs.sessKey(this);
        if (!skNow.equals(lastSess)) {
            lastSess = skNow;
            reloadAll();
        }
        if (!receiverOn) {
            IntentFilter f = new IntentFilter();
            f.addAction(App.ACTION_LOGIN); f.addAction(App.ACTION_LOGOUT); f.addAction(App.ACTION_REFRESH);
            ContextCompat.registerReceiver(this, receiver, f, ContextCompat.RECEIVER_NOT_EXPORTED);
            receiverOn = true;
        }
        keepAlive.removeCallbacks(ping);
        keepAlive.postDelayed(ping, 420000);
        Api.silentPost(this, "integralController/wapreq/myIntegralRankInfo", new JSONObject(), null);
        if (Prefs.lockOn(this) && !lockPassed && !lockPending) {
            lockPending = true;
            lockLauncher.launch(new Intent(this, LockActivity.class));
        }
    }

    @Override protected void onStop() {
        super.onStop();
        if (Demo.enabled) return;
        keepAlive.removeCallbacks(ping);
        if (receiverOn) { try { unregisterReceiver(receiver); } catch (Exception ignored) {} receiverOn = false; }
        if (Prefs.lockOn(this)) lockPassed = false;
    }
}
