package com.example.aihomework;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Navigation with a single coherent icon family and IME-safe chat layout. */
public final class Nav {
    private Nav() { }
    private static SharedPreferences sp(Context c) { return c.getSharedPreferences("ui", Context.MODE_PRIVATE); }
    public static String themeMode(Context c) { return sp(c).getString("theme_mode", "system"); }
    public static boolean dark(Context c) {
        String mode = themeMode(c);
        if ("dark".equals(mode)) return true;
        if ("light".equals(mode)) return false;
        return (c.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK)
                == Configuration.UI_MODE_NIGHT_YES;
    }
    public static boolean animations(Context c) { return sp(c).getBoolean("anim", true); }

    public static Context wrap(Context base) {
        String mode = themeMode(base);
        if ("system".equals(mode)) return base;
        Configuration cfg = new Configuration(base.getResources().getConfiguration());
        cfg.uiMode = (cfg.uiMode & ~Configuration.UI_MODE_NIGHT_MASK)
                | ("dark".equals(mode) ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO);
        return base.createConfigurationContext(cfg);
    }

    public static void refresh(Activity a) {
        boolean night = (a.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        String mode = themeMode(a);
        if (("dark".equals(mode) && !night) || ("light".equals(mode) && night)) a.recreate();
    }

    public static void attach(final Activity a, final int current) {
        final ViewGroup content = (ViewGroup) a.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        if (content.getChildAt(0) instanceof LinearLayout
                && Boolean.TRUE.equals(content.getChildAt(0).getTag())) return;

        if (Build.VERSION.SDK_INT >= 21) {
            a.getWindow().setStatusBarColor(a.getResources().getColor(R.color.bg));
            a.getWindow().setNavigationBarColor(a.getResources().getColor(R.color.bg));
            if (Build.VERSION.SDK_INT >= 23) {
                int flags = a.getWindow().getDecorView().getSystemUiVisibility();
                if (!dark(a)) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                } else {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    if (Build.VERSION.SDK_INT >= 26) flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
                a.getWindow().getDecorView().setSystemUiVisibility(flags);
            }
        }

        View page = content.getChildAt(0);
        content.removeView(page);
        final LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(a.getResources().getColor(R.color.bg));
        root.setTag(Boolean.TRUE);
        root.addView(page, new LinearLayout.LayoutParams(-1, 0, 1f));

        if (current == 3) {
            LinearLayout extras = new LinearLayout(a);
            extras.setOrientation(LinearLayout.VERTICAL);
            extras.setPadding(dp(a, 12), dp(a, 4), dp(a, 12), dp(a, 4));
            extras.addView(action(a, "Thiết lập ứng dụng & nút nổi", new View.OnClickListener() {
                @Override public void onClick(View v) { a.startActivity(new Intent(a, MainActivity.class)); }
            }));
            extras.addView(action(a, "Giao diện: " + themeLabel(themeMode(a)), new View.OnClickListener() {
                @Override public void onClick(View v) { chooseTheme(a); }
            }));
            extras.addView(action(a, "Hiệu ứng: " + (animations(a) ? "Bật" : "Tắt"), new View.OnClickListener() {
                @Override public void onClick(View v) { sp(a).edit().putBoolean("anim", !animations(a)).apply(); a.recreate(); }
            }));
            extras.addView(action(a, "Sao lưu dữ liệu ZIP", new View.OnClickListener() {
                @Override public void onClick(View v) { Backup.start(a, true); }
            }));
            extras.addView(action(a, "Khôi phục dữ liệu ZIP", new View.OnClickListener() {
                @Override public void onClick(View v) { Backup.start(a, false); }
            }));
            root.addView(extras);
        }

        LinearLayout shell = new LinearLayout(a);
        shell.setOrientation(LinearLayout.HORIZONTAL);
        shell.setGravity(Gravity.CENTER);
        shell.setPadding(dp(a, 6), dp(a, 6), dp(a, 6), dp(a, 6));
        GradientDrawable shellBg = new GradientDrawable();
        shellBg.setColor(a.getResources().getColor(R.color.card));
        shellBg.setCornerRadius(dp(a, 23));
        shellBg.setStroke(dp(a, 1), dark(a) ? 0x443A4770 : 0x1A596780);
        shell.setBackground(shellBg);
        if (Build.VERSION.SDK_INT >= 21) shell.setElevation(dp(a, 10));

        final String[] labels = {"Trang chủ", "AI Chat", "Lịch sử", "Cài đặt", "Lịch"};
        final Class<?>[] screens = {HomeActivity.class, ChatActivity.class,
                ResultActivity.class, SettingsActivity.class, CalendarActivity.class};
        // Keep the Activity IDs stable while presenting tabs in a natural order.
        final int[] order = {0, 1, 4, 2, 3};
        for (int ix = 0; ix < order.length; ix++) {
            final int to = order[ix];
            final boolean selected = to == current;
            LinearLayout item = new LinearLayout(a);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(a, 2), dp(a, 5), dp(a, 2), dp(a, 5));

            NebulaIconView icon = new NebulaIconView(a, to, selected);
            item.addView(icon, new LinearLayout.LayoutParams(dp(a, 25), dp(a, 25)));
            TextView caption = new TextView(a);
            caption.setText(labels[to]);
            caption.setTextSize(9.5f);
            caption.setGravity(Gravity.CENTER);
            caption.setSingleLine(true);
            caption.setTextColor(selected ? 0xFFFFFFFF : a.getResources().getColor(R.color.text_sub));
            caption.setTypeface(null, selected ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL);
            LinearLayout.LayoutParams capLp = new LinearLayout.LayoutParams(-1, -2);
            capLp.topMargin = dp(a, 3);
            item.addView(caption, capLp);

            if (selected) {
                GradientDrawable active = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                        new int[]{0xFF735DFF, 0xFF25BFCB});
                active.setCornerRadius(dp(a, 17));
                item.setBackground(active);
            } else if (Build.VERSION.SDK_INT >= 21) {
                android.util.TypedValue out = new android.util.TypedValue();
                a.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, out, true);
                if (out.resourceId != 0) item.setBackgroundResource(out.resourceId);
            }
            item.setContentDescription(labels[to]);
            item.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    if (to == current) return;
                    Intent intent = new Intent(a, screens[to]);
                    intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
                    a.startActivity(intent);
                    if (animations(a)) a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                }
            });
            if (animations(a)) item.setOnTouchListener(new View.OnTouchListener() {
                @Override public boolean onTouch(View v, android.view.MotionEvent e) {
                    if (e.getAction() == android.view.MotionEvent.ACTION_DOWN)
                        v.animate().scaleX(.94f).scaleY(.94f).setDuration(80).start();
                    if (e.getAction() == android.view.MotionEvent.ACTION_UP
                            || e.getAction() == android.view.MotionEvent.ACTION_CANCEL)
                        v.animate().scaleX(1f).scaleY(1f).setDuration(120).start();
                    return false;
                }
            });
            shell.addView(item, new LinearLayout.LayoutParams(0, dp(a, 58), 1f));
        }

        final LinearLayout holder = new LinearLayout(a);
        holder.setGravity(Gravity.CENTER);
        holder.setPadding(dp(a, 12), dp(a, 5), dp(a, 12), dp(a, 9));
        holder.addView(shell, new LinearLayout.LayoutParams(-1, -2));
        root.addView(holder);
        content.addView(root);

        // Chat is an immersive workspace: remove bottom navigation entirely while
        // typing or reading a conversation. This prevents taps near the composer
        // from being interpreted as History/Settings navigation on compact screens.
        final boolean immersiveChat = current == 1;
        if (immersiveChat) holder.setVisibility(View.GONE);
        final View decor = a.getWindow().getDecorView();
        final ViewTreeObserver observer = decor.getViewTreeObserver();
        observer.addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            private final Rect visible = new Rect();
            @Override public void onGlobalLayout() {
                if (holder.getParent() == null) return;
                if (immersiveChat) {
                    holder.setVisibility(View.GONE);
                    holder.setClickable(false);
                    holder.setFocusable(false);
                    return;
                }
                decor.getWindowVisibleDisplayFrame(visible);
                int rootHeight = decor.getRootView().getHeight();
                int keyboardHeight = rootHeight - visible.bottom;
                boolean keyboard = keyboardHeight > dp(a, 135);
                holder.setVisibility(keyboard ? View.GONE : View.VISIBLE);
                holder.setClickable(!keyboard);
                holder.setFocusable(!keyboard);
            }
        });

        if (animations(a)) {
            page.setAlpha(0f);
            page.setTranslationY(dp(a, 10));
            page.animate().alpha(1f).translationY(0f).setDuration(220).start();
        }
    }

    /** Hide the bottom navigation as soon as the Chat composer gets focus. */
    public static void setImeVisible(Activity activity, boolean visible) {
        ViewGroup content = (ViewGroup) activity.findViewById(android.R.id.content);
        if (content == null || content.getChildCount() == 0) return;
        View rootView = content.getChildAt(0);
        if (!(rootView instanceof ViewGroup)) return;
        ViewGroup root = (ViewGroup) rootView;
        if (root.getChildCount() < 2) return;
        View holder = root.getChildAt(root.getChildCount() - 1);
        if (visible) holder.setVisibility(View.GONE);
        else holder.requestLayout(); // Global-layout listener decides whether IME is really closed.
    }

    private static String themeLabel(String mode) {
        if ("light".equals(mode)) return "Sáng";
        if ("dark".equals(mode)) return "Tối";
        return "Theo hệ thống";
    }

    private static void chooseTheme(final Activity a) {
        final String[] labels = {"Theo hệ thống", "Giao diện sáng", "Giao diện tối"};
        final String[] values = {"system", "light", "dark"};
        int selected = 0;
        for (int i = 0; i < values.length; i++) if (values[i].equals(themeMode(a))) selected = i;
        new android.app.AlertDialog.Builder(a)
                .setTitle("Chọn giao diện")
                .setSingleChoiceItems(labels, selected, new android.content.DialogInterface.OnClickListener() {
                    @Override public void onClick(android.content.DialogInterface dialog, int which) {
                        sp(a).edit().putString("theme_mode", values[which]).apply();
                        dialog.dismiss();
                        a.recreate();
                    }
                }).setNegativeButton("Đóng", null).show();
    }

    private static TextView action(Activity a, String text, View.OnClickListener listener) {
        TextView v = new TextView(a);
        v.setText(text);
        v.setTextSize(13);
        v.setTextColor(a.getResources().getColor(R.color.text));
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(dp(a, 14), dp(a, 10), dp(a, 14), dp(a, 10));
        v.setOnClickListener(listener);
        return v;
    }

    private static int dp(Context c, float value) {
        return (int) (value * c.getResources().getDisplayMetrics().density + .5f);
    }

}
