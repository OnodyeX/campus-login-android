package com.onodyex.campuslogin;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {

    private static final int POLL_MS = 20000;
    private static final String[] SUFFIX_VALUES = {"", "@dx", "@lt", "@yd"};
    private static final int COLOR_OK = 0xFF1A7F37;
    private static final int COLOR_BAD = 0xFFC0392B;
    private static final int COLOR_IDLE = 0xFF888888;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService pool = Executors.newSingleThreadExecutor();
    private final SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm:ss", Locale.US);

    private Store store;
    private EditText accountView;
    private EditText passwordView;
    private Spinner suffixView;
    private CheckBox rememberView;
    private CheckBox autoLoginView;
    private CheckBox autoFinishView;
    private TextView statusView;
    private TextView logView;
    private Button loginBtn;
    private Button logoutBtn;
    private Button refreshBtn;

    private boolean busy;
    private boolean autoMode;

    private final Runnable pollTask = new Runnable() {
        @Override
        public void run() {
            refresh(true);
            main.postDelayed(this, POLL_MS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new Store(this);

        accountView = findViewById(R.id.account);
        passwordView = findViewById(R.id.password);
        suffixView = findViewById(R.id.suffix);
        rememberView = findViewById(R.id.remember);
        autoLoginView = findViewById(R.id.autoLogin);
        autoFinishView = findViewById(R.id.autoFinish);
        statusView = findViewById(R.id.statusText);
        logView = findViewById(R.id.logText);
        loginBtn = findViewById(R.id.loginBtn);
        logoutBtn = findViewById(R.id.logoutBtn);
        refreshBtn = findViewById(R.id.refreshBtn);

        ArrayAdapter<CharSequence> adapter = ArrayAdapter.createFromResource(
                this, R.array.suffixes, android.R.layout.simple_spinner_item);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        suffixView.setAdapter(adapter);

        loadFields();

        loginBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                doLogin();
            }
        });
        logoutBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmLogout();
            }
        });
        refreshBtn.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                refresh(false);
            }
        });
        rememberView.setOnCheckedChangeListener(new android.widget.CompoundButton.OnCheckedChangeListener() {
            @Override
            public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                saveFields();
            }
        });
        android.widget.CompoundButton.OnCheckedChangeListener autoListener =
                new android.widget.CompoundButton.OnCheckedChangeListener() {
                    @Override
                    public void onCheckedChanged(android.widget.CompoundButton buttonView, boolean isChecked) {
                        store.setAutoOptions(autoLoginView.isChecked(), autoFinishView.isChecked());
                    }
                };
        autoLoginView.setOnCheckedChangeListener(autoListener);
        autoFinishView.setOnCheckedChangeListener(autoListener);

        log("就绪。密码用 Android Keystore 加密保存在本机。");

        // 从桌面图标打开、并且勾了"自动登录"时，直接尝试登录并在成功后退出
        autoMode = getIntent().getBooleanExtra("auto", false) || store.getAutoLogin();
        if (autoMode && store.getAutoLogin()) {
            String account = store.getAccount();
            String password = store.getPassword();
            if (!account.isEmpty() && !password.isEmpty()) {
                main.postDelayed(new Runnable() {
                    @Override
                    public void run() {
                        doLogin();
                    }
                }, 400);
            }
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        main.postDelayed(pollTask, 600);
    }

    @Override
    protected void onPause() {
        main.removeCallbacks(pollTask);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        pool.shutdownNow();
        super.onDestroy();
    }

    // ---------------- 界面辅助 ----------------

    private void setBusy(boolean value) {
        busy = value;
        loginBtn.setEnabled(!value);
        logoutBtn.setEnabled(!value);
        refreshBtn.setEnabled(!value);
    }

    private void setStatus(final String text, final int color) {
        runOnUiThread(new Runnable() {
            @Override
            public void run() {
                statusView.setText(text);
                statusView.setTextColor(color);
            }
        });
    }

    private void log(String message) {
        String line = timeFormat.format(new Date()) + "  " + message + "\n";
        logView.append(line);
    }

    private String suffixValue() {
        int index = suffixView.getSelectedItemPosition();
        if (index < 0 || index >= SUFFIX_VALUES.length) {
            return "";
        }
        return SUFFIX_VALUES[index];
    }

    private void loadFields() {
        accountView.setText(store.getAccount());
        String suffix = store.getSuffix();
        int index = 0;
        for (int i = 0; i < SUFFIX_VALUES.length; i++) {
            if (SUFFIX_VALUES[i].equals(suffix)) {
                index = i;
                break;
            }
        }
        suffixView.setSelection(index);
        rememberView.setChecked(store.getRemember());
        autoLoginView.setChecked(store.getAutoLogin());
        autoFinishView.setChecked(store.getAutoFinish());
        if (store.getRemember()) {
            passwordView.setText(store.getPassword());
        }
    }

    private void saveFields() {
        store.save(accountView.getText().toString().trim(), suffixValue(),
                passwordView.getText().toString(), rememberView.isChecked(), store.getPortal());
    }

    private String fullAccount() {
        String account = accountView.getText().toString().trim();
        if (account.isEmpty() || account.contains("@")) {
            return account;
        }
        return account + suffixValue();
    }

    /** 自动模式下，登录成功后关掉窗口，不在后台常驻。 */
    private void maybeAutoFinish() {
        if (!autoMode || !store.getAutoFinish()) {
            return;
        }
        Toast.makeText(this, "已登录，自动退出", Toast.LENGTH_SHORT).show();
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                finish();
            }
        }, 900);
    }

    // ---------------- 刷新状态 ----------------

    private void refresh(final boolean silent) {
        if (busy) {
            return;
        }
        if (!silent) {
            setStatus("● 查询中…", COLOR_IDLE);
        }
        final String ip = store.getPortal();
        pool.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    final JSONObject info = Portal.status(ip);
                    final boolean online = Portal.isOnline(info);
                    final String text = Portal.statusText(info);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText((online ? "● " : "○ ") + text);
                            statusView.setTextColor(online ? COLOR_OK : COLOR_IDLE);
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            statusView.setText("● 无法连接认证服务器");
                            statusView.setTextColor(COLOR_BAD);
                            if (!silent) {
                                log("状态查询失败：" + e.getMessage());
                            }
                        }
                    });
                }
            }
        });
    }

    // ---------------- 登录 ----------------

    private void doLogin() {
        if (busy) {
            return;
        }
        final String account = fullAccount();
        final String password = passwordView.getText().toString();
        if (account.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "请先填写账号和密码", Toast.LENGTH_SHORT).show();
            return;
        }
        saveFields();
        setBusy(true);
        log("正在登录 " + account + " …");
        final String ip = store.getPortal();

        pool.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject info = Portal.status(ip);
                    if (Portal.isOnline(info)) {
                        String current = Portal.accountOf(info);
                        String shortName = account.split("@")[0];
                        if (shortName.length() > 0 && current.contains(shortName)) {
                            runOnUiThread(new Runnable() {
                                @Override
                                public void run() {
                                    setBusy(false);
                                    log("当前已经在线");
                                    maybeAutoFinish();
                                }
                            });
                            refresh(true);
                            return;
                        }
                        final String cur = current;
                        runOnUiThread(new Runnable() {
                            @Override
                            public void run() {
                                new AlertDialog.Builder(MainActivity.this)
                                        .setTitle("切换账号")
                                        .setMessage("当前在线账号：" + cur + "\n\n先注销它，再用 "
                                                + account + " 登录吗？")
                                        .setPositiveButton("切换", new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                loginRequest(ip, account, password, true);
                                            }
                                        })
                                        .setNegativeButton("取消", new DialogInterface.OnClickListener() {
                                            @Override
                                            public void onClick(DialogInterface dialog, int which) {
                                                setBusy(false);
                                            }
                                        })
                                        .show();
                            }
                        });
                        return;
                    }
                    loginRequest(ip, account, password, false);
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            setStatus("● 无法连接认证服务器", COLOR_BAD);
                            log("登录失败：" + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    private void loginRequest(final String ip, final String account, final String password,
                              final boolean switchFirst) {
        setBusy(true);
        pool.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    if (switchFirst) {
                        try {
                            Portal.logout(ip);
                            Thread.sleep(800);
                        } catch (Exception ignored) {
                        }
                    }
                    JSONObject resp = Portal.login(ip, account, password);
                    final Portal.Result result = Portal.loginMessage(resp);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            if (result.ok) {
                                setStatus("● " + result.message, COLOR_OK);
                                log(result.message);
                                maybeAutoFinish();
                            } else {
                                setStatus("● 登录失败", COLOR_BAD);
                                log("登录失败：" + result.message);
                                Toast.makeText(MainActivity.this, result.message, Toast.LENGTH_LONG).show();
                            }
                        }
                    });
                    refresh(true);
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            setStatus("● 登录失败", COLOR_BAD);
                            log("登录失败：" + e.getMessage());
                        }
                    });
                }
            }
        });
    }

    // ---------------- 注销 ----------------

    private void confirmLogout() {
        if (busy) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("注销")
                .setMessage("确定要注销当前账号吗？")
                .setPositiveButton("注销", new DialogInterface.OnClickListener() {
                    @Override
                    public void onClick(DialogInterface dialog, int which) {
                        doLogout();
                    }
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void doLogout() {
        setBusy(true);
        final String ip = store.getPortal();
        pool.execute(new Runnable() {
            @Override
            public void run() {
                try {
                    JSONObject resp = Portal.logout(ip);
                    final boolean ok = Portal.isOnline(resp);
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            log(ok ? "已注销" : "注销失败（可能本来就不在线）");
                        }
                    });
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        @Override
                        public void run() {
                            setBusy(false);
                            log("注销失败：" + e.getMessage());
                        }
                    });
                }
                refresh(true);
            }
        });
    }
}
