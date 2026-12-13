package com.kaiser.cody;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.ContentValues;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/**
 * لوحة تحكم موقع مطعم النجاشي.
 * كل قسم في صفحة، وكل صنف في صفحة، وكل حفظ بينشر على الموقع.
 */
public class MainActivity extends Activity {

    static final int BG = 0xFF14120F, CARD = 0xF21A1710, LINE = 0x33E9B64A;
    static final int FIELD = 0xFF100E0B, GOLDSOFT = 0xCCE9B64A;
    static final int GOLD = 0xFFE9B64A, CREAM = 0xFFEFE6D6, DIM = 0xFF9B917F;
    static final int RED = 0xFFE06C5A, GREEN = 0xFF7BB661;
    static final int REQ_PHOTO = 71;

    Store store;
    final ArrayDeque<Runnable> stack = new ArrayDeque<>();
    Runnable current;
    final Handler ui = new Handler(Looper.getMainLooper());
    JSONObject photoTarget;
    String menuQuery = "";
    /** أي قسم الدرج بيعلّم عليه في الشاشة اللي فاتحة دلوقتي. */
    String activeKey = null;

    /* ================= lifecycle ================= */

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        store = new Store(this);
        Model.load(store.read("draft-site.json"), store.read("draft-menu.json"),
                store.read("draft-offers.json"), store.read("draft-feasts.json"));
        if (store.read("draft-menu.json") == null) {
            Model.load(store.read("site.json"), store.read("menu.json"),
                    store.read("offers.json"), store.read("feasts.json"));
        }
        if (store.key().isEmpty()) go(keyScreen(true));
        else { go(homeScreen()); refreshQuietly(); }
    }

    @Override
    protected void onPause() {
        super.onPause();
        saveDraft();
    }

    @Override
    public void onBackPressed() {
        if (!stack.isEmpty()) { current = stack.pop(); current.run(); }
        else super.onBackPressed();
    }

    void go(Runnable screen) {
        if (current != null) stack.push(current);
        current = screen;
        screen.run();
    }

    void back() {
        if (!stack.isEmpty()) { current = stack.pop(); current.run(); }
        else finish();
    }

    /* ================= الهيكل ================= */

    void root(View body) { show(body, activeKey, true); }

    /** كل شاشة: نفس الأرضية الداكنة، ونفس الدرج الجانبي، محتوى بس هو اللي بيختلف. */
    void show(View body, String active, boolean scroll) {
        FrameLayout frame = new FrameLayout(this);
        frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        frame.setBackgroundColor(BG);
        View content = body;
        if (scroll) {
            ScrollView sc = new ScrollView(this);
            sc.setFillViewport(true);
            sc.setBackgroundColor(BG);
            sc.addView(body);
            content = sc;
        }
        frame.addView(content, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        if (active == null) {
            drawer = null;
        } else {
            FrameLayout layer = drawerLayer(active);
            frame.addView(layer, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            drawer = layer;
            drawer.setVisibility(View.GONE);
            drawerShown = false;
        }
        setContentView(frame);
    }

    FrameLayout drawerLayer(final String active) {
        FrameLayout layer = new FrameLayout(this);
        layer.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        View scrim = new View(this);
        scrim.setBackgroundColor(0xC4000000);
        scrim.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { closeDrawer(); }
        });
        layer.addView(scrim, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        panel.setPadding(dp(16), dp(22), dp(16), dp(18));
        GradientDrawable pb = new GradientDrawable();
        pb.setColor(0xFA131009);
        pb.setStroke(dp(1), 0x55E9B64A);
        panel.setBackground(pb);
        panel.addView(artImg("brand_logo.png"), lin(96, 87));
        View rule = goldRule(0x44);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        rl.topMargin = dp(10);
        rl.bottomMargin = dp(16);
        panel.addView(rule, rl);

        panel.addView(drawerRow("الرئيسية", "ic_home.png", "home".equals(active), homeScreen()));
        panel.addView(drawerRow("المنيو", "ic_book.png", "menu".equals(active), menuScreen()));
        panel.addView(drawerRow("العروض", "ic_offers.png", "offers".equals(active), offersScreen()));
        panel.addView(drawerRow("صواني العزومات", "ic_platter.png", "platters".equals(active), plattersScreen()));
        panel.addView(drawerRow("إعدادات المطعم", "ic_settings.png", "site".equals(active), siteScreen()));

        FrameLayout.LayoutParams plp = new FrameLayout.LayoutParams(
                dp(288), ViewGroup.LayoutParams.MATCH_PARENT);
        plp.gravity = Gravity.START;
        layer.addView(panel, plp);
        return layer;
    }

    /* ================= الشكل ================= */

    int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    LinearLayout page() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setPadding(dp(16), dp(6), dp(16), dp(34));
        return l;
    }

    TextView tv(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setLineSpacing(dp(4), 1f);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** زرار أيقونة مربع: رجوع، أو قايمة. */
    View iconButton(String icon, View.OnClickListener onClick) {
        FrameLayout f = new FrameLayout(this);
        f.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(13));
        bg.setColor(0xCC1E1B15);
        bg.setStroke(dp(1), 0x66E9B64A);
        f.setBackground(bg);
        ImageView iv = artImg(icon);
        iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
        FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(dp(22), dp(22));
        ilp.gravity = Gravity.CENTER;
        f.addView(iv, ilp);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
        lp.setMarginEnd(dp(10));
        f.setLayoutParams(lp);
        if (onClick != null) f.setOnClickListener(onClick);
        return f;
    }

    /** عنوان الشاشة: رجوع، القايمة، اللوجو، وبعدها أيقونة القسم واسمه وأكشن واحد. */
    void header(LinearLayout page, String icon, String title, String actionLabel,
                View.OnClickListener action, boolean withBack) {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(0, dp(10), 0, 0);
        if (withBack) {
            top.addView(iconButton("ic_back.png", new View.OnClickListener() {
                public void onClick(View v) { back(); }
            }));
        }
        if (drawer != null) {
            top.addView(iconButton("ic_menu.png", new View.OnClickListener() {
                public void onClick(View v) { openDrawer(); }
            }));
        }
        View gap = new View(this);
        top.addView(gap, new LinearLayout.LayoutParams(0, dp(1), 1f));
        top.addView(artImg("brand_logo.png"), lin(62, 56));
        page.addView(top);

        if (title != null && !title.isEmpty()) {
            LinearLayout trow = new LinearLayout(this);
            trow.setOrientation(LinearLayout.HORIZONTAL);
            trow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            trow.setGravity(Gravity.CENTER_VERTICAL);
            if (icon != null) trow.addView(artImg(icon), lin(24, 24));
            TextView t = tv(title, 22, GOLD, true);
            t.setSingleLine(true);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (icon != null) tp.setMarginStart(dp(10));
            trow.addView(t, tp);
            if (actionLabel != null) {
                TextView a = tv(actionLabel, 14, 0xFF1A1408, true);
                a.setGravity(Gravity.CENTER);
                a.setPadding(dp(16), dp(10), dp(16), dp(10));
                GradientDrawable ab = new GradientDrawable();
                ab.setCornerRadius(dp(12));
                ab.setColor(GOLD);
                a.setBackground(ab);
                a.setOnClickListener(action);
                LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                alp.setMarginStart(dp(10));
                trow.addView(a, alp);
            }
            LinearLayout.LayoutParams trp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            trp.topMargin = dp(14);
            page.addView(trow, trp);
        }

        View rule = goldRule(0x33);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
        rp.topMargin = dp(12);
        rp.bottomMargin = dp(14);
        page.addView(rule, rp);
    }

    /** صندوق بحث بأيقونة عدسة جوه الحقل. */
    View searchBox(EditText e) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(13), dp(2), dp(13), dp(2));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(FIELD);
        bg.setStroke(dp(1), 0x3DE9B64A);
        l.setBackground(bg);
        l.addView(artImg("ic_search.png"), lin(20, 20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        lp.setMarginStart(dp(10));
        l.addView(e, lp);
        LinearLayout.LayoutParams olp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        olp.topMargin = dp(2);
        olp.bottomMargin = dp(10);
        l.setLayoutParams(olp);
        return l;
    }

    TextView sectionLabel(String s) {
        TextView t = tv(s, 11, GOLDSOFT, true);
        t.setLetterSpacing(0.06f);
        t.setPadding(dp(4), dp(16), dp(4), dp(8));
        return t;
    }

    View card(View... children) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setPadding(dp(16), dp(15), dp(16), dp(15));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        bg.setColor(CARD);
        bg.setStroke(dp(1), LINE);
        l.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        l.setLayoutParams(lp);
        for (View c : children) l.addView(c);
        return l;
    }

    View row(String label, String sub, String badge, View.OnClickListener onClick) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(15), dp(13), dp(15), dp(13));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(CARD);
        bg.setStroke(dp(1), 0x2EE9B64A);
        l.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(9);
        l.setLayoutParams(lp);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        texts.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        texts.addView(tv(label, 16, CREAM, true));
        if (sub != null && !sub.isEmpty()) texts.addView(tv(sub, 12.5f, DIM, false));
        l.addView(texts);

        if (badge != null && !badge.isEmpty()) {
            TextView b = tv(badge, 11, GOLD, true);
            b.setPadding(dp(9), dp(4), dp(9), dp(4));
            GradientDrawable bb = new GradientDrawable();
            bb.setCornerRadius(dp(20));
            bb.setStroke(dp(1), 0x66E9B64A);
            b.setBackground(bb);
            l.addView(b);
        }
        ImageView chev = artImg("ic_chevron.png");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(dp(18), dp(18));
        cp.setMarginStart(dp(8));
        l.addView(chev, cp);
        if (onClick != null) l.setOnClickListener(onClick);
        return l;
    }

    EditText field(String label, String hint, String value, boolean multiline, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(16);
        e.setTextColor(CREAM);
        e.setHintTextColor(0xFF6E6558);
        e.setInputType(inputType);
        e.setBackgroundColor(0x00000000);
        e.setPadding(dp(12), dp(11), dp(12), dp(11));
        if (multiline) { e.setMinLines(2); e.setGravity(Gravity.TOP | Gravity.RIGHT); }
        return e;
    }

    /** حقل بعنوانه، جوه كارت. */
    View labelled(String label, EditText e) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        TextView t = tv(label, 11, GOLDSOFT, true);
        t.setPadding(dp(2), 0, dp(2), 0);
        l.addView(t);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(FIELD);
        bg.setStroke(dp(1), LINE);
        e.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(7);
        lp.bottomMargin = dp(13);
        l.addView(e, lp);
        return l;
    }

    Button primary(String label, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(0xFF1A1408);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        bg.setColor(GOLD);
        b.setBackground(bg);
        b.setMinHeight(dp(52));
        b.setOnClickListener(onClick);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    /** أكشن ثانوي على شكل سطر، مش زرار تحتيها زرار. */
    View textAction(String label, int color, View.OnClickListener onClick) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(15), dp(13), dp(15), dp(13));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(CARD);
        bg.setStroke(dp(1), 0x2EE9B64A);
        l.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(9);
        l.setLayoutParams(lp);
        l.addView(tv(label, 15, color, true));
        l.setOnClickListener(onClick);
        return l;
    }

    /** زرار بإطار دهبي: «تغيير الصورة» وأخواتها. */
    View outlineButton(String label, String icon, View.OnClickListener onClick) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setGravity(Gravity.CENTER);
        l.setPadding(dp(14), dp(11), dp(14), dp(11));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(12));
        bg.setColor(0x1FE9B64A);
        bg.setStroke(dp(1), 0x88E9B64A);
        l.setBackground(bg);
        if (icon != null) {
            l.addView(artImg(icon), lin(18, 18));
            TextView t0 = tv(label, 14, GOLD, true);
            LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tp.setMarginStart(dp(8));
            l.addView(t0, tp);
        } else {
            l.addView(tv(label, 14, GOLD, true));
        }
        if (onClick != null) l.setOnClickListener(onClick);
        return l;
    }

    /** حقل حالة بعنوانه فوقه: زي «متاح» و«معروض». */
    View toggleField(String label, String value, int color, View.OnClickListener onClick) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        l.setPadding(dp(15), dp(13), dp(15), dp(13));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(16));
        bg.setColor(CARD);
        bg.setStroke(dp(1), 0x2EE9B64A);
        l.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(11);
        l.setLayoutParams(lp);
        TextView t = tv(label, 11, GOLDSOFT, true);
        t.setPadding(dp(2), 0, dp(2), 0);
        l.addView(t);

        LinearLayout rowl = new LinearLayout(this);
        rowl.setOrientation(LinearLayout.HORIZONTAL);
        rowl.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        rowl.setGravity(Gravity.CENTER_VERTICAL);
        rowl.setPadding(dp(12), dp(11), dp(12), dp(11));
        GradientDrawable rb = new GradientDrawable();
        rb.setCornerRadius(dp(12));
        rb.setColor(FIELD);
        rb.setStroke(dp(1), LINE);
        rowl.setBackground(rb);

        View dot = new View(this);
        GradientDrawable dg = new GradientDrawable();
        dg.setShape(GradientDrawable.OVAL);
        dg.setColor(color);
        dot.setBackground(dg);
        LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(dp(9), dp(9));
        dp2.setMarginEnd(dp(9));
        rowl.addView(dot, dp2);

        TextView v = tv(value, 15, color, true);
        v.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        rowl.addView(v);
        rowl.addView(tv("تغيير", 12, GOLDSOFT, true));
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rl.topMargin = dp(7);
        l.addView(rowl, rl);
        if (onClick != null) rowl.setOnClickListener(onClick);
        return l;
    }

    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    void dialog(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message).setPositiveButton("تمام", null).show();
    }

    /* ================= الشاشة الأولى: المفتاح ================= */

    Runnable keyScreen(final boolean first) {
        return new Runnable() {
            public void run() {
                activeKey = null;
                LinearLayout l = page();
                header(l, null, "مفتاح الموقع", null, null, !first);
                l.addView(card(
                        tv("ده مفتاح Neocities بتاع الموقع (API key)، مش توكن GitHub.", 15, CREAM, false),
                        tv("تلاقيه في Neocities: Settings ← Site ← API key.", 14, DIM, false),
                        tv("البرنامج بيحتفظ بيه على الموبايل بس، ومش بيتبعت لأي حد.", 14, DIM, false)
                ));
                final EditText e = field("مفتاح Neocities (API key)", "الصق المفتاح هنا", "", false,
                        InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
                l.addView(labelled("المفتاح", e));
                final TextView status = tv("", 14, RED, false);
                status.setPadding(dp(4), 0, dp(4), dp(8));
                l.addView(status);
                l.addView(primary("تحقق واتحفظ", new View.OnClickListener() {
                    public void onClick(View v) {
                        final String key = e.getText().toString().trim();
                        if (key.isEmpty()) { status.setText("اكتب المفتاح الأول."); return; }
                        status.setTextColor(DIM);
                        status.setText("بنتأكد من المفتاح…");
                        new Thread(new Runnable() {
                            public void run() {
                                try {
                                    JSONObject info = Api.info(key);
                                    JSONObject site = info.optJSONObject("info");
                                    final String name = site == null ? "" : site.optString("sitename", "");
                                    store.setKey(key);
                                    ui.post(new Runnable() {
                                        public void run() {
                                            toast("المفتاح شغال" + (name.isEmpty() ? "" : " — " + name));
                                            current = null; stack.clear();
                                            go(homeScreen());
                                            refreshQuietly();
                                        }
                                    });
                                } catch (final Api.Fail f) {
                                    ui.post(new Runnable() {
                                        public void run() { status.setTextColor(RED); status.setText(f.getMessage()); }
                                    });
                                }
                            }
                        }).start();
                    }
                }));
                if (!store.key().isEmpty()) {
                    l.addView(textAction("امسح المفتاح من الموبايل", RED, new View.OnClickListener() {
                        public void onClick(View v) { store.setKey(""); toast("المفتاح اتمسح"); back(); }
                    }));
                }
                root(l);
            }
        };
    }

    /* ================= الرئيسية ================= */

    /* ================= الرئيسية: المشهد ================= */

    /** صور الواجهة من مجلد assets. */
    Bitmap art(String name) {
        InputStream in = null;
        try {
            in = getAssets().open(name);
            return BitmapFactory.decodeStream(in);
        } catch (Exception e) {
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) { }
        }
    }

    ImageView artImg(String name) {
        ImageView v = new ImageView(this);
        v.setImageBitmap(art(name));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return v;
    }

    LinearLayout.LayoutParams lin(int wdp, int hdp) {
        return new LinearLayout.LayoutParams(dp(wdp), dp(hdp));
    }

    View drawer;
    boolean drawerShown;

    void openDrawer() {
        if (drawer == null) return;
        drawerShown = true;
        drawer.setVisibility(View.VISIBLE);
        try {
            drawer.setAlpha(0f);
            drawer.animate().alpha(1f).setDuration(150).start();
        } catch (Throwable ignored) {
            drawer.setAlpha(1f);
        }
    }

    void closeDrawer() {
        if (drawer == null) return;
        drawerShown = false;
        drawer.setVisibility(View.GONE);
    }

    /** سطر في القايمة الجانبية: أيقونة خط رفيع + الاسم. */
    View drawerRow(String label, String icon, boolean active, final Runnable target) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        r.setPadding(dp(14), dp(13), dp(14), dp(13));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(13));
        if (active) {
            bg.setColor(0x26E9B64A);
            bg.setStroke(dp(1), GOLD);
        } else {
            bg.setColor(0x00000000);
            bg.setStroke(dp(1), 0x00000000);
        }
        r.setBackground(bg);
        r.addView(artImg(icon), lin(24, 24));
        TextView t = tv(label, 16, active ? GOLD : CREAM, active);
        t.setGravity(Gravity.CENTER_VERTICAL | Gravity.RIGHT);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tp.setMarginStart(dp(14));
        r.addView(t, tp);
        r.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                closeDrawer();
                go(target);
            }
        });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(6);
        r.setLayoutParams(lp);
        return r;
    }

    View goldRule(int alpha) {
        View v = new View(this);
        v.setBackgroundColor((alpha << 24) | 0x00E9B64A);
        v.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)));
        return v;
    }

    Runnable homeScreen() {
        return new Runnable() {
            public void run() {
                FrameLayout frame = new FrameLayout(MainActivity.this);
                frame.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                frame.setBackgroundColor(BG);

                ImageView bg = new ImageView(MainActivity.this);
                bg.setImageBitmap(art("home_bg.webp"));
                bg.setScaleType(ImageView.ScaleType.CENTER_CROP);
                frame.addView(bg, new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

                ImageView hero = new ImageView(MainActivity.this);
                hero.setImageBitmap(art("home_hero.webp"));
                hero.setScaleType(ImageView.ScaleType.FIT_CENTER);
                FrameLayout.LayoutParams hp = new FrameLayout.LayoutParams(dp(420), dp(472));
                hp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
                frame.addView(hero, hp);

                LinearLayout bar = new LinearLayout(MainActivity.this);
                bar.setOrientation(LinearLayout.HORIZONTAL);
                bar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                bar.setGravity(Gravity.CENTER_VERTICAL);
                bar.setPadding(dp(16), dp(8), dp(16), 0);
                ImageView menuBtn = new ImageView(MainActivity.this);
                menuBtn.setImageBitmap(art("ic_menu.png"));
                menuBtn.setScaleType(ImageView.ScaleType.FIT_CENTER);
                GradientDrawable mb = new GradientDrawable();
                mb.setCornerRadius(dp(13));
                mb.setColor(0xCC1E1B15);
                mb.setStroke(dp(1), 0x66E9B64A);
                menuBtn.setBackground(mb);
                menuBtn.setPadding(dp(11), dp(11), dp(11), dp(11));
                menuBtn.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) { openDrawer(); }
                });
                bar.addView(menuBtn, new LinearLayout.LayoutParams(dp(44), dp(44)));
                View gap = new View(MainActivity.this);
                bar.addView(gap, new LinearLayout.LayoutParams(0, dp(1), 1f));
                bar.addView(artImg("brand_logo.png"), lin(100, 90));
                FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.gravity = Gravity.TOP;
                frame.addView(bar, blp);

                LinearLayout head = new LinearLayout(MainActivity.this);
                head.setOrientation(LinearLayout.VERTICAL);
                head.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                head.setGravity(Gravity.CENTER_HORIZONTAL);
                head.addView(artImg("brand_crown.png"), lin(84, 42));
                TextView title = tv("أهلاً بكم في تطبيق كايزر\nلإدارة مطاعم النجاشي", 19, GOLD, true);
                title.setGravity(Gravity.CENTER);
                title.setLineSpacing(dp(5), 1f);
                title.setPadding(dp(26), dp(8), dp(26), 0);
                head.addView(title);
                FrameLayout.LayoutParams hlp = new FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                hlp.gravity = Gravity.TOP;
                hlp.topMargin = dp(92);
                frame.addView(head, hlp);

                show(frame, "home", false);
            }
        };
    }

    String lastPublish() {
        String s = store.prefs().getString("lastPublish", "");
        if (s.trim().isEmpty()) return "الموقع ما اتنشرش من التطبيق لسه.";
        return "آخر نشر من التطبيق: " + prettyTime(s);
    }

    /** Turns the stored UTC stamp into a plain local date and time. */
    static String prettyTime(String stamp) {
        String[] patterns = { "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", "yyyy-MM-dd'T'HH:mm:ss'Z'", "yyyy-MM-dd HH:mm:ss.SSS", "yyyy-MM-dd HH:mm:ss" };
        for (String pat : patterns) {
            try {
                java.text.SimpleDateFormat in = new java.text.SimpleDateFormat(pat, java.util.Locale.US);
                in.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
                java.util.Date d = in.parse(stamp.trim());
                java.text.SimpleDateFormat out = new java.text.SimpleDateFormat("d/M/yyyy h:mm a", java.util.Locale.US);
                return out.format(d);
            } catch (Exception ignored) { }
        }
        String t = stamp.replace("T", " ").replace("Z", "").trim();
        return t.length() > 16 ? t.substring(0, 16) : t;
    }

    void openSite() {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(Api.SITE))); }
        catch (Exception e) { dialog("مش قادرين نفتح المتصفح", Api.SITE); }
    }

    /* ================= المنيو ================= */

    Runnable menuScreen() {
        return new Runnable() {
            public void run() {
                activeKey = "menu";
                LinearLayout l = page();
                header(l, "ic_book.png", "المنيو", "نشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }, true);

                final EditText search = field("دور على صنف", "دور على صنف بالاسم", menuQuery, false, InputType.TYPE_CLASS_TEXT);
                l.addView(searchBox(search));

                final LinearLayout results = new LinearLayout(MainActivity.this);
                results.setOrientation(LinearLayout.VERTICAL);
                results.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

                final LinearLayout cats = new LinearLayout(MainActivity.this);
                cats.setOrientation(LinearLayout.VERTICAL);
                cats.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

                l.addView(results);
                final TextView catsLabel = sectionLabel("الأقسام");
                l.addView(catsLabel);
                l.addView(cats);

                JSONArray list = Model.categories();
                if (list.length() == 0) cats.addView(card(tv("مفيش أقسام لسه", 15, CREAM, true),
                        tv("اضغط «+ قسم جديد» واكتب اسم القسم، وبعدها ضيف الأصناف جواه.", 13, DIM, false)));
                for (int i = 0; i < list.length(); i++) {
                    final JSONObject c = list.optJSONObject(i);
                    if (c == null) continue;
                    final int n = Model.items(c).length();
                    cats.addView(row(c.optString("name", ""), n + " صنف", "", new View.OnClickListener() {
                        public void onClick(View v) { go(categoryScreen(c)); }
                    }));
                }
                l.addView(sectionLabel("إضافة"));
                l.addView(primary("+ قسم جديد", new View.OnClickListener() {
                    public void onClick(View v) {
                        JSONObject nc = Model.addCategory("قسم جديد");
                        saveDraft();
                        go(categoryScreen(nc));
                    }
                }));

                final Runnable render = new Runnable() {
                    public void run() {
                        String q = menuQuery.trim();
                        if (q.isEmpty()) {
                            results.removeAllViews();
                            results.setVisibility(View.GONE);
                            cats.setVisibility(View.VISIBLE);
                            catsLabel.setVisibility(View.VISIBLE);
                            return;
                        }
                        cats.setVisibility(View.GONE);
                        catsLabel.setVisibility(View.GONE);
                        results.setVisibility(View.VISIBLE);
                        results.removeAllViews();
                        int found = 0;
                        JSONArray all = Model.categories();
                        for (int i = 0; i < all.length(); i++) {
                            final JSONObject c = all.optJSONObject(i);
                            if (c == null) continue;
                            JSONArray its = Model.items(c);
                            for (int j = 0; j < its.length(); j++) {
                                final JSONObject it = its.optJSONObject(j);
                                if (it == null || !Model.matches(it, q)) continue;
                                found++;
                                results.addView(row(it.optString("name", ""), c.optString("name", "") + " · " + money(it), "", new View.OnClickListener() {
                                    public void onClick(View v) { go(itemScreen(c, it)); }
                                }));
                            }
                        }
                        if (found == 0) results.addView(card(tv("مفيش صنف بالاسم ده", 15, CREAM, true)));
                    }
                };

                search.addTextChangedListener(new TextWatcher() {
                    public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
                    public void onTextChanged(CharSequence s, int a, int b, int c) { }
                    public void afterTextChanged(Editable s) {
                        menuQuery = s.toString();
                        if (Model.isBundleCode(menuQuery)) {
                            menuQuery = "";
                            search.setText("");
                            go(filesScreen());
                            return;
                        }
                        if (Model.isDevCode(menuQuery)) {
                            menuQuery = "";
                            search.setText("");
                            go(devScreen());
                            return;
                        }
                        render.run();
                    }
                });
                render.run();
                root(l);
            }
        };
    }

    Runnable categoryScreen(final JSONObject cat) {
        return new Runnable() {
            public void run() {
                activeKey = "menu";
                LinearLayout l = page();
                header(l, "ic_book.png", str(cat, "name").isEmpty() ? "قسم جديد" : "قسم: " + str(cat, "name"), "نشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }, true);

                final EditText name = field("اسم القسم", "اسم القسم", cat.optString("name", ""), false, InputType.TYPE_CLASS_TEXT);
                final EditText note = field("ملاحظة", "سطر صغير تحت اسم القسم (اختياري)", cat.optString("note", ""), false, InputType.TYPE_CLASS_TEXT);
                bind(name, cat, "name", false);
                bind(note, cat, "note", false);
                l.addView(sectionLabel("بيانات القسم"));
                l.addView(card(labelled("الاسم", name), labelled("ملاحظة", note)));

                l.addView(sectionLabel("الأصناف في القسم"));
                JSONArray its = Model.items(cat);
                if (its.length() == 0) {
                    l.addView(card(tv("مفيش أصناف في القسم ده", 15, CREAM, true),
                            tv("اضغط «صنف جديد» واكتب اسمه وسعره.", 13, DIM, false)));
                }
                for (int i = 0; i < its.length(); i++) {
                    final JSONObject it = its.optJSONObject(i);
                    if (it == null) continue;
                    String img = str(it, "__photo").isEmpty() && str(it, "image").isEmpty() ? "" : "في صورة";
                    String sub = money(it) + (img.isEmpty() ? "" : " · " + img);
                    l.addView(row(it.optString("name", ""), sub, it.optBoolean("available", true) ? "" : "مخفي", new View.OnClickListener() {
                        public void onClick(View v) { go(itemScreen(cat, it)); }
                    }));
                }
                l.addView(sectionLabel("إضافة صنف"));
                l.addView(primary("+ صنف جديد", new View.OnClickListener() {
                    public void onClick(View v) { go(itemScreen(cat, Model.addItem(cat))); }
                }));
                l.addView(sectionLabel("حذف"));
                l.addView(textAction("مسح القسم", RED, new View.OnClickListener() {
                    public void onClick(View v) { confirmDeleteCategory(cat); }
                }));
                root(l);
            }
        };
    }

    Runnable itemScreen(final JSONObject cat, final JSONObject item) {
        return new Runnable() {
            public void run() {
                activeKey = "menu";
                LinearLayout l = page();
                header(l, "ic_platter.png", str(item, "name").isEmpty() ? "صنف جديد" : str(item, "name"), "نشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }, true);

                /* الصورة */
                addPhotoBlock(l, item);

                /* البيانات */
                final EditText name = field("الاسم", "اسم الصنف", item.optString("name", ""), false, InputType.TYPE_CLASS_TEXT);
                final EditText desc = field("الوصف", "وصف قصير", item.optString("desc", ""), true, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                final EditText price = field("السعر", "السعر بالجنيه، سيبه فاضي = حسب الطلب",
                        item.isNull("price") ? "" : money(item), false, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                final EditText unit = field("الوحدة", "بالكيلو / الطبق / الفرد", item.optString("unit", ""), false, InputType.TYPE_CLASS_TEXT);
                bind(name, item, "name", false);
                bind(desc, item, "desc", false);
                bind(price, item, "price", true);
                bind(unit, item, "unit", false);
                l.addView(sectionLabel("البيانات"));
                l.addView(card(labelled("الاسم", name), labelled("الوصف", desc), labelled("السعر", price), labelled("الوحدة", unit)));

                /* الظهور */
                l.addView(sectionLabel("الظهور"));
                l.addView(toggleField("متاح", item.optBoolean("available", true) ? "ظاهر في المنيو ✓" : "مخفي من المنيو",
                        item.optBoolean("available", true) ? GREEN : DIM,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                try { item.put("available", !item.optBoolean("available", true)); } catch (Exception ignored) { }
                                saveDraft();
                                current.run();
                            }
                        }));

                l.addView(sectionLabel("الحفظ"));
                l.addView(primary("حفظ ونشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }));
                l.addView(textAction("مسح الصنف", RED, new View.OnClickListener() {
                    public void onClick(View v) { confirmDeleteItem(cat, item); }
                }));
                root(l);
            }
        };
    }

    /* ================= العروض ================= */

    Runnable offersScreen() {
        return new Runnable() {
            public void run() {
                activeKey = "offers";
                LinearLayout l = page();
                header(l, "ic_offers.png", "العروض", "نشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }, true);
                JSONArray os = Model.offersArray();
                l.addView(sectionLabel("العروض الحالية"));
                if (os.length() == 0) l.addView(card(tv("مفيش عروض لسه", 15, CREAM, true),
                        tv("اضغط «عرض جديد» واكتب عنوانه وسعره.", 13, DIM, false)));
                for (int i = 0; i < os.length(); i++) {
                    final JSONObject o = os.optJSONObject(i);
                    if (o == null) continue;
                    l.addView(row(o.optString("title", ""), money(o) + (o.optString("badge", "").isEmpty() ? "" : " · " + o.optString("badge")),
                            o.optBoolean("active", true) ? "" : "موقوف", new View.OnClickListener() {
                                public void onClick(View v) { go(offerScreen(o)); }
                            }));
                }
                l.addView(sectionLabel("إضافة عرض"));
                l.addView(primary("+ عرض جديد", new View.OnClickListener() {
                    public void onClick(View v) { go(offerScreen(Model.addOffer())); }
                }));
                root(l);
            }
        };
    }

    Runnable offerScreen(final JSONObject offer) {
        return new Runnable() {
            public void run() {
                activeKey = "offers";
                LinearLayout l = page();
                header(l, "ic_offers.png", str(offer, "title").isEmpty() ? "عرض جديد" : str(offer, "title"), "نشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }, true);
                addPhotoBlock(l, offer);
                final EditText title = field("العنوان", "عنوان العرض", offer.optString("title", ""), false, InputType.TYPE_CLASS_TEXT);
                final EditText badge = field("الشريط", "مثال: الأكثر طلباً", offer.optString("badge", ""), false, InputType.TYPE_CLASS_TEXT);
                final EditText desc = field("الوصف", "وصف العرض", offer.optString("desc", ""), true, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                final EditText price = field("السعر", "السعر بالجنيه، فاضي = حسب الطلب",
                        offer.isNull("price") ? "" : money(offer), false, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                bind(title, offer, "title", false);
                bind(badge, offer, "badge", false);
                bind(desc, offer, "desc", false);
                bind(price, offer, "price", true);
                l.addView(sectionLabel("البيانات"));
                l.addView(card(labelled("العنوان", title), labelled("الشريط", badge), labelled("الوصف", desc), labelled("السعر", price)));
                l.addView(sectionLabel("الظهور"));
                l.addView(toggleField("معروض", offer.optBoolean("active", true) ? "العرض ظاهر في الموقع ✓" : "العرض موقوف",
                        offer.optBoolean("active", true) ? GREEN : DIM,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                try { offer.put("active", !offer.optBoolean("active", true)); } catch (Exception ignored) { }
                                saveDraft();
                                current.run();
                            }
                        }));
                l.addView(sectionLabel("الحفظ"));
                l.addView(primary("حفظ ونشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }));
                l.addView(textAction("مسح العرض", RED, new View.OnClickListener() {
                    public void onClick(View v) {
                        Model.removeOffer(offer);
                        saveDraft();
                        toast("العرض اتمسح — انشر علشان يتشال من الموقع");
                        back();
                    }
                }));
                root(l);
            }
        };
    }

    /* ================= العزومات والصواني ================= */

    Runnable plattersScreen() {
        return new Runnable() {
            public void run() {
                activeKey = "platters";
                LinearLayout l = page();
                header(l, "ic_platter.png", "العزومات والصواني", "نشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }, true);
                JSONArray ps = Model.plattersArray();
                l.addView(sectionLabel("الصواني الحالية"));
                if (ps.length() == 0) l.addView(card(tv("مفيش صواني لسه", 15, CREAM, true),
                        tv("ضيف صينية بصورة واسم ووصف وسعر، وهتظهر في صفحة العزومات على الموقع.", 13, DIM, false)));
                for (int i = 0; i < ps.length(); i++) {
                    final JSONObject p = ps.optJSONObject(i);
                    if (p == null) continue;
                    String sub = money(p) + (str(p, "image").isEmpty() && str(p, "__photo").isEmpty() ? "" : " · في صورة");
                    l.addView(row(p.optString("title", ""), sub, p.optBoolean("active", true) ? "" : "موقوف", new View.OnClickListener() {
                        public void onClick(View v) { go(platterScreen(p)); }
                    }));
                }
                l.addView(sectionLabel("إضافة صينية"));
                l.addView(primary("+ صينية جديدة", new View.OnClickListener() {
                    public void onClick(View v) { go(platterScreen(Model.addPlatter())); }
                }));
                root(l);
            }
        };
    }

    Runnable platterScreen(final JSONObject platter) {
        return new Runnable() {
            public void run() {
                activeKey = "platters";
                LinearLayout l = page();
                header(l, "ic_platter.png", str(platter, "title").isEmpty() ? "صينية جديدة" : str(platter, "title"), "نشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }, true);
                addPhotoBlock(l, platter);
                final EditText title = field("الاسم", "اسم الصينية", platter.optString("title", ""), false, InputType.TYPE_CLASS_TEXT);
                final EditText desc = field("الوصف", "بتكفي كام فرد، وفيها إيه", platter.optString("desc", ""), true, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                final EditText price = field("السعر", "السعر بالجنيه، فاضي = حسب الطلب",
                        platter.isNull("price") ? "" : money(platter), false, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
                bind(title, platter, "title", false);
                bind(desc, platter, "desc", false);
                bind(price, platter, "price", true);
                l.addView(sectionLabel("البيانات"));
                l.addView(card(labelled("الاسم", title), labelled("الوصف", desc), labelled("السعر", price)));
                l.addView(sectionLabel("الظهور"));
                l.addView(toggleField("معروضة", platter.optBoolean("active", true) ? "الصينية ظاهرة في الموقع ✓" : "الصينية موقوفة",
                        platter.optBoolean("active", true) ? GREEN : DIM,
                        new View.OnClickListener() {
                            public void onClick(View v) {
                                try { platter.put("active", !platter.optBoolean("active", true)); } catch (Exception ignored) { }
                                saveDraft();
                                current.run();
                            }
                        }));
                l.addView(sectionLabel("الحفظ"));
                l.addView(primary("حفظ ونشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }));
                l.addView(textAction("مسح الصينية", RED, new View.OnClickListener() {
                    public void onClick(View v) {
                        Model.removePlatter(platter);
                        saveDraft();
                        toast("الصينية اتمسحت — انشر علشان تتشال من الموقع");
                        back();
                    }
                }));
                root(l);
            }
        };
    }

    /** بلوك الصورة المشترك بين الصنف والعرض والصينية. */
    void addPhotoBlock(LinearLayout page, final JSONObject target) {
        String pending = str(target, "__photo");
        File pf = pending.isEmpty() ? null : new File(pending);
        Bitmap bmp = pf != null && pf.exists() ? Photo.preview(pf) : null;

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        box.setPadding(dp(15), dp(14), dp(15), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(18));
        bg.setColor(CARD);
        bg.setStroke(dp(1), LINE);
        box.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        box.setLayoutParams(lp);
        TextView plabel = tv("الصورة", 11, GOLDSOFT, true);
        plabel.setLetterSpacing(0.06f);
        plabel.setPadding(dp(2), 0, dp(2), dp(10));
        box.addView(plabel);

        if (bmp != null) {
            ImageView iv = new ImageView(this);
            iv.setImageBitmap(bmp);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(200)));
            box.addView(iv);
        } else {
            LinearLayout slot = new LinearLayout(this);
            slot.setOrientation(LinearLayout.VERTICAL);
            slot.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            slot.setGravity(Gravity.CENTER_HORIZONTAL);
            slot.setPadding(dp(10), dp(46), dp(10), dp(10));
            GradientDrawable sg = new GradientDrawable();
            sg.setCornerRadius(dp(14));
            sg.setColor(0x0FE9B64A);
            sg.setStroke(dp(1), 0x3DE9B64A);
            slot.setBackground(sg);
            slot.addView(artImg("ic_plus.png"), lin(26, 26));
            TextView ph = tv(str(target, "image").isEmpty() ? "من غير صورة" : "الصورة محفوظة على الموقع", 13, DIM, false);
            ph.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams php = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            php.topMargin = dp(8);
            slot.addView(ph, php);
            box.addView(slot, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(150)));
        }
        View pb = outlineButton(bmp != null ? "تغيير الصورة" : "اختار صورة", bmp != null ? null : "ic_plus.png",
                new View.OnClickListener() {
                    public void onClick(View v) { pickPhoto(target); }
                });
        LinearLayout.LayoutParams pbl = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pbl.topMargin = dp(12);
        box.addView(pb, pbl);
        page.addView(box);
    }

    /* ================= بيانات الموقع ================= */

    Runnable siteScreen() {
        return new Runnable() {
            public void run() {
                JSONObject brand = Model.site.optJSONObject("brand");
                if (brand == null) {
                    brand = Model.emptySite().optJSONObject("brand");
                    try { Model.site.put("brand", brand); } catch (Exception ignored) { }
                }
                final JSONObject b = brand;

                activeKey = "site";
                LinearLayout l = page();
                header(l, "ic_settings.png", "بيانات الموقع", "نشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }, true);

                EditText name = field("الاسم", "اسم المطعم", b.optString("name", ""), false, InputType.TYPE_CLASS_TEXT);
                EditText tag = field("السطر", "سطر تعريفي", b.optString("tagline", ""), false, InputType.TYPE_CLASS_TEXT);
                EditText slogan = field("الشعار", "الشعار", b.optString("slogan", ""), false, InputType.TYPE_CLASS_TEXT);
                EditText addr = field("العنوان", "العنوان", b.optString("address", ""), false, InputType.TYPE_CLASS_TEXT);
                bind(name, b, "name", false);
                bind(tag, b, "tagline", false);
                bind(slogan, b, "slogan", false);
                bind(addr, b, "address", false);
                l.addView(sectionLabel("المطعم"));
                l.addView(card(labelled("الاسم", name), labelled("السطر التعريفي", tag), labelled("الشعار", slogan), labelled("العنوان", addr)));

                EditText wa = field("الرقم", "رقم واتساب الطلبات", b.optString("orderWhatsapp", ""), false, InputType.TYPE_CLASS_PHONE);
                EditText cc = field("الكود", "كود الدولة", b.optString("countryCode", "20"), false, InputType.TYPE_CLASS_NUMBER);
                EditText cur = field("العملة", "العملة", b.optString("currency", "ج.م"), false, InputType.TYPE_CLASS_TEXT);
                bind(wa, b, "orderWhatsapp", false);
                bind(cc, b, "countryCode", false);
                bind(cur, b, "currency", false);
                l.addView(sectionLabel("الأرقام"));
                l.addView(card(labelled("رقم واتساب الطلبات", wa), labelled("كود الدولة", cc), labelled("العملة", cur)));

                JSONArray halls = Model.site.optJSONArray("halls");
                if (halls == null) { halls = new JSONArray(); try { Model.site.put("halls", halls); } catch (Exception ignored) { } }
                l.addView(sectionLabel("القاعات"));
                for (int i = 0; i < halls.length(); i++) {
                    JSONObject h = halls.optJSONObject(i);
                    if (h == null) continue;
                    EditText ht = field("الاسم", "اسم القاعة", h.optString("title", ""), false, InputType.TYPE_CLASS_TEXT);
                    EditText hd = field("الوصف", "وصف القاعة", h.optString("desc", ""), true, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                    bind(ht, h, "title", false);
                    bind(hd, h, "desc", false);
                    l.addView(card(tv("قاعة " + (i + 1), 13, DIM, true), labelled("الاسم", ht), labelled("الوصف", hd)));
                }
                l.addView(primary("حفظ ونشر", new View.OnClickListener() {
                    public void onClick(View v) { publish(); }
                }));
                root(l);
            }
        };
    }


    /* ================= صفحة المطور (مخفية، بنفس صفحة الموقع والجيم) ================= */

    Runnable devScreen() {
        return new Runnable() {
            public void run() {
                activeKey = "";
                LinearLayout l = page();
                header(l, "ic_code.png", "مطور التطبيق", null, null, true);

                LinearLayout box = new LinearLayout(MainActivity.this);
                box.setOrientation(LinearLayout.VERTICAL);
                box.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                box.setGravity(Gravity.CENTER_HORIZONTAL);
                box.setPadding(dp(6), dp(6), dp(6), dp(10));

                LinearLayout mark = new LinearLayout(MainActivity.this);
                mark.setOrientation(LinearLayout.VERTICAL);
                mark.setGravity(Gravity.CENTER);
                GradientDrawable mbg = new GradientDrawable();
                mbg.setShape(GradientDrawable.OVAL);
                mbg.setCornerRadius(dp(66));
                mbg.setColor(0x00000000);
                mbg.setStroke(dp(1), 0x99E9B64A);
                mark.setBackground(mbg);
                TextView k = tv("K", 54, GOLD, true);
                k.setTypeface(Typeface.SERIF);
                k.setGravity(Gravity.CENTER);
                mark.addView(k, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
                LinearLayout.LayoutParams mlp = new LinearLayout.LayoutParams(dp(132), dp(132));
                mlp.bottomMargin = dp(14);
                box.addView(mark, mlp);

                TextView about = tv("عن التطبيق", 13, DIM, true);
                about.setGravity(Gravity.CENTER);
                box.addView(about, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView who = tv("M. Kaiser", 24, GOLD, true);
                who.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                wlp.topMargin = dp(6);
                box.addView(who, wlp);

                View rule = new View(MainActivity.this);
                GradientDrawable rg = new GradientDrawable();
                rg.setCornerRadius(dp(1));
                rg.setColor(GOLD);
                rule.setBackground(rg);
                LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(54), dp(2));
                rlp.topMargin = dp(12);
                rlp.bottomMargin = dp(18);
                box.addView(rule, rlp);

                LinearLayout contact = new LinearLayout(MainActivity.this);
                contact.setOrientation(LinearLayout.HORIZONTAL);
                contact.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                contact.setGravity(Gravity.CENTER_VERTICAL);
                contact.setPadding(dp(16), dp(14), dp(16), dp(14));
                GradientDrawable cbg = new GradientDrawable();
                cbg.setCornerRadius(dp(16));
                cbg.setColor(CARD);
                cbg.setStroke(dp(1), 0x47E9B64A);
                contact.setBackground(cbg);
                contact.addView(artImg("ic_chat.png"), lin(20, 20));
                TextView clabel = tv("تواصل معي", 12, GOLDSOFT, true);
                LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                clp.setMarginEnd(dp(10));
                contact.addView(clabel, clp);
                TextView num = tv("\u200E+201024759375\u200E", 16, CREAM, true);
                num.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
                num.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
                contact.addView(num);
                contact.setOnClickListener(new View.OnClickListener() {
                    public void onClick(View v) {
                        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/201024759375"))); }
                        catch (Exception e) { dialog("مش قادرين نفتح واتساب", "https://wa.me/201024759375"); }
                    }
                });
                box.addView(contact, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                TextView desc = tv("صُنع بعناية لتطبيق النجاشي: تعديل المنيو والعروض والصواني، والنشر على الموقع على طول.", 13, DIM, false);
                desc.setGravity(Gravity.CENTER);
                LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                dlp.topMargin = dp(22);
                box.addView(desc, dlp);

                View div = new View(MainActivity.this);
                div.setBackgroundColor(0x14FFFFFF);
                LinearLayout.LayoutParams vlp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1));
                vlp.topMargin = dp(22);
                vlp.bottomMargin = dp(14);
                box.addView(div, vlp);

                TextView copy = tv("\u200E© 2026 M. Kaiser. All rights reserved.\u200E", 11, 0xFF9B917F, false);
                copy.setGravity(Gravity.CENTER);
                box.addView(copy, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

                LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                blp.topMargin = dp(24);
                l.addView(box, blp);
                l.addView(textAction("رجوع", GOLD, new View.OnClickListener() {
                    public void onClick(View v) { back(); }
                }));
                root(l);
            }
        };
    }

    /* ================= ملفات الموقع (مخفية) ================= */

    Runnable filesScreen() {
        return new Runnable() {
            public void run() {
                activeKey = "";
                LinearLayout l = page();
                header(l, "ic_file.png", "ملفات الموقع", null, null, true);
                l.addView(card(
                        tv("الموقع كله في ملف واحد", 16, CREAM, true),
                        tv("الصفحات والتصميم والصور وملفات البيانات وصفحة المنيو، والبيانات مكتوبة من اللي في التطبيق دلوقتي.", 13, DIM, false)
                ));
                final TextView size = tv("بنحسب الحجم…", 14, DIM, false);
                size.setPadding(dp(4), dp(2), dp(4), dp(10));
                l.addView(size);
                l.addView(primary("جهّز الملف", new View.OnClickListener() {
                    public void onClick(View v) { buildBundle(); }
                }));
                l.addView(sectionLabel("بعد ما ينزل"));
                l.addView(card(
                        tv("1. فك الضغط في مجلد على الكمبيوتر.", 14, CREAM, false),
                        tv("2. ارفع محتويات المجلد زي ما هي على أي استضافة، وindex.html في الجذر.", 14, CREAM, false),
                        tv("3. الموقع بيشتغل على طول، من غير قاعدة بيانات.", 14, CREAM, false),
                        tv("ولو حد تاني هيمسك الموقع، ابعتهوله الملف زي ما هو.", 13, DIM, false)
                ));
                final String key = store.key();
                if (key.isEmpty()) {
                    l.addView(card(tv("محتاج مفتاح الموقع الأول", 15, CREAM, true),
                            tv("من غير المفتاح مش هنقدر نجيب ملفات التصميم من الاستضافة.", 13, DIM, false)));
                } else {
                    new Thread(new Runnable() {
                        public void run() {
                            try {
                                List<SiteBundle.Item> plan = SiteBundle.plan(key, Model.site, Model.menu, Model.offers, Model.feasts, Model.stamp());
                                long total = 0;
                                for (SiteBundle.Item i : plan) total += i.size;
                                final String line = plan.size() + " ملف · " + mb(total);
                                ui.post(new Runnable() { public void run() { size.setText(line); } });
                            } catch (final Api.Fail f) {
                                ui.post(new Runnable() { public void run() { size.setTextColor(RED); size.setText(f.getMessage()); } });
                            }
                        }
                    }).start();
                }
                root(l);
            }
        };
    }

    void buildBundle() {
        final String key = store.key();
        if (key.isEmpty()) { dialog("محتاج مفتاح الموقع", "حط مفتاح الموقع الأول."); return; }
        final ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage("بنجهز ملف الموقع…");
        pd.setCancelable(false);
        pd.show();
        new Thread(new Runnable() {
            public void run() {
                try {
                    final SiteBundle.Result r = SiteBundle.build(key, Model.site, Model.menu, Model.offers, Model.feasts,
                            store.exportsDir(), Model.stamp());
                    final boolean copied = copyToDownloads(r.file);
                    ui.post(new Runnable() {
                        public void run() {
                            pd.dismiss();
                            shareFile(r.file, copied, "ملف الموقع جاهز",
                                    r.file.getName() + "\n" + r.files + " ملف · " + mb(r.bytes));
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() { pd.dismiss(); dialog("الملف مطلعش", String.valueOf(e.getMessage())); }
                    });
                }
            }
        }).start();
    }

    static String mb(long bytes) {
        if (bytes < 1024 * 1024) return Math.max(1, bytes / 1024) + " كيلوبايت";
        return String.format(java.util.Locale.US, "%.1f", bytes / 1048576.0) + " ميجا";
    }

    /* ================= تعديل وحفظ ================= */

    static String str(JSONObject o, String key) {
        if (o == null || o.isNull(key)) return "";
        String v = o.optString(key, "");
        return "null".equals(v) ? "" : v;
    }

    static String money(JSONObject o) {
        if (o == null || o.isNull("price")) return "حسب الطلب";
        double d = o.optDouble("price", Double.NaN);
        if (Double.isNaN(d)) return "حسب الطلب";
        return d == Math.rint(d) ? String.valueOf((long) d) + " ج.م" : String.valueOf(d) + " ج.م";
    }

    void bind(final EditText e, final JSONObject target, final String key, final boolean numeric) {
        e.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) { }
            public void onTextChanged(CharSequence s, int a, int b, int c) { }
            public void afterTextChanged(Editable s) {
                try {
                    String v = s.toString().trim();
                    if (numeric) {
                        if (v.isEmpty()) target.put(key, JSONObject.NULL);
                        else target.put(key, Double.parseDouble(v.replace('٫', '.').replace(",", "")));
                    } else {
                        target.put(key, s.toString());
                    }
                } catch (Exception ignored) { }
            }
        });
    }

    void saveDraft() {
        try {
            write("draft-site.json", Model.siteJson(Model.stamp()));
            write("draft-menu.json", Model.menuJson(Model.stamp()));
            write("draft-offers.json", Model.offersJson(Model.stamp()));
            write("draft-feasts.json", Model.feastsJson(Model.stamp()));
        } catch (Exception ignored) { }
    }

    void write(String name, String text) {
        try {
            FileOutputStream out = new FileOutputStream(new File(store.stateDir(), name));
            out.write(text.getBytes("UTF-8"));
            out.close();
        } catch (Exception ignored) { }
    }

    void confirmDeleteCategory(final JSONObject cat) {
        new AlertDialog.Builder(this)
                .setTitle("مسح القسم؟")
                .setMessage("هيتشال «" + cat.optString("name", "") + "» وكل أصنافه من الموقع بعد النشر.")
                .setPositiveButton("امسح", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Model.removeCategory(cat);
                        saveDraft();
                        toast("القسم اتمسح — انشر علشان يتشال من الموقع");
                        back();
                    }
                })
                .setNegativeButton("رجوع", null)
                .show();
    }

    void confirmDeleteItem(final JSONObject cat, final JSONObject item) {
        new AlertDialog.Builder(this)
                .setTitle("مسح الصنف؟")
                .setMessage("هيتشال «" + item.optString("name", "") + "» من الموقع بعد النشر.")
                .setPositiveButton("امسح", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        Model.removeItem(cat, item);
                        saveDraft();
                        toast("الصنف اتمسح — انشر علشان يتشال من الموقع");
                        back();
                    }
                })
                .setNegativeButton("رجوع", null)
                .show();
    }

    /* ================= الصور ================= */

    void pickPhoto(JSONObject target) {
        photoTarget = target;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try { startActivityForResult(Intent.createChooser(i, "اختار صورة"), REQ_PHOTO); }
        catch (Exception e) { dialog("مفيش تطبيق صور", "مش لاقيين تطبيق نختار منه صورة."); }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PHOTO || res != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final JSONObject target = photoTarget;
        if (target == null) return;
        toast("بنجهز الصورة…");
        new Thread(new Runnable() {
            public void run() {
                try {
                    byte[] bytes = Photo.compress(MainActivity.this, uri);
                    String name = "pending-" + str(target, "id") + "-" + System.currentTimeMillis() + ".jpg";
                    final File saved = store.savePhoto(name, bytes);
                    if (saved == null) throw new Exception("مش قادرين نحفظ الصورة");
                    target.put("__photo", saved.getAbsolutePath());
                    saveDraft();
                    ui.post(new Runnable() {
                        public void run() {
                            toast("الصورة اتجهزت (" + Math.max(1, bytes.length / 1024) + " كيلوبايت)");
                            current.run();
                        }
                    });
                } catch (final Exception e) {
                    ui.post(new Runnable() { public void run() { dialog("الصورة مش اتظبطت", String.valueOf(e.getMessage())); } });
                }
            }
        }).start();
    }

    /* ================= النشر ================= */

    void publish() {
        final String key = store.key();
        if (key.isEmpty()) { dialog("محتاج مفتاح الموقع", "افتح شاشة مفتاح الموقع وحط المفتاح الأول."); return; }
        List<String> problems = Model.problems();
        if (!problems.isEmpty()) {
            StringBuilder b = new StringBuilder();
            for (String p : problems) b.append("• ").append(p).append("\n");
            dialog("قبل النشر", b.toString().trim());
            return;
        }
        final ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage("بيتم النشر على الموقع…");
        pd.setCancelable(false);
        pd.show();

        new Thread(new Runnable() {
            public void run() {
                try {
                    String stamp = Model.stamp();
                    List<Api.Part> parts = new ArrayList<>();
                    List<String> oldPhotos = new ArrayList<>();
                    List<String> missing = new ArrayList<>();
                    List<String[]> newPhotos = new ArrayList<>();

                    collectPhotos(Model.categories(), true, stamp, parts, oldPhotos, missing, newPhotos);
                    collectPhotos(new JSONArray().put(Model.offers), false, stamp, parts, oldPhotos, missing, newPhotos);
                    collectPhotos(new JSONArray().put(Model.feasts), false, stamp, parts, oldPhotos, missing, newPhotos);

                    if (!missing.isEmpty()) {
                        StringBuilder b = new StringBuilder("الصور دي مش موجودة على الموبايل، اختارها تاني:\n");
                        for (String m : missing) b.append("• ").append(m).append("\n");
                        throw new Api.Fail(0, b.toString().trim());
                    }

                    String site = Model.siteJson(stamp);
                    String menu = Model.menuJson(stamp);
                    String offers = Model.offersJson(stamp);
                    String feasts = Model.feastsJson(stamp);
                    String index = Model.indexJson(stamp);
                    String html = SiteHtml.build(Model.site, Model.menu, Model.offers, Model.feasts);

                    parts.add(new Api.Part("data/site.json", utf8(site), "application/json"));
                    parts.add(new Api.Part("data/menu.json", utf8(menu), "application/json"));
                    parts.add(new Api.Part("data/offers.json", utf8(offers), "application/json"));
                    parts.add(new Api.Part("data/feasts.json", utf8(feasts), "application/json"));
                    parts.add(new Api.Part("data/index.json", utf8(index), "application/json"));
                    parts.add(new Api.Part("menu.html", utf8(html), "text/html; charset=utf-8"));

                    Api.upload(key, parts);

                    /* نسخة كاملة على الموبايل، من غير أي زرار ولا كلام */
                    store.saveState(site, menu, offers, feasts, index, html);
                    for (String[] p : newPhotos) {
                        File f = new File(p[1]);
                        if (f.exists()) store.savePhoto(p[0], Photo.read(f));
                    }
                    saveDraft();
                    store.prefs().edit().putString("lastPublish", Model.isoNow()).apply();
                    for (String old : oldPhotos) {
                        try { Api.delete(key, old); } catch (Exception ignored) { }
                    }

                    final String summary = Model.categories().length() + " قسم · " + Model.itemCount() + " صنف · "
                            + Model.offersArray().length() + " عرض · " + Model.plattersArray().length() + " صينية";
                    ui.post(new Runnable() {
                        public void run() { pd.dismiss(); published(summary); }
                    });
                } catch (final Api.Fail f) {
                    ui.post(new Runnable() { public void run() { pd.dismiss(); failed(f.getMessage()); } });
                } catch (final Exception e) {
                    ui.post(new Runnable() {
                        public void run() { pd.dismiss(); failed("حصلت مشكلة غير متوقعة: " + e.getMessage()); }
                    });
                }
            }
        }).start();
    }

    void collectPhotos(JSONArray groups, boolean isMenu, String stamp, List<Api.Part> parts,
                       List<String> oldPhotos, List<String> missing, List<String[]> newPhotos) throws Exception {
        for (int i = 0; i < groups.length(); i++) {
            JSONObject c = groups.optJSONObject(i);
            if (c == null) continue;
            JSONArray entries = isMenu ? Model.items(c) : c.optJSONArray("offers");
            if (entries == null) entries = c.optJSONArray("platters");
            if (entries == null) continue;
            for (int j = 0; j < entries.length(); j++) {
                JSONObject it = entries.optJSONObject(j);
                if (it == null) continue;
                String pending = str(it, "__photo");
                if (pending.isEmpty()) continue;
                File f = new File(pending);
                if (!f.exists()) { missing.add(it.optString(isMenu ? "name" : "title", "")); continue; }
                byte[] bytes = Photo.read(f);
                String name = it.optString("id", "img") + "-" + stamp + ".jpg";
                String path = "assets/img/menu/" + name;
                parts.add(new Api.Part(path, bytes, "image/jpeg"));
                String old = str(it, "image");
                if (old.startsWith("assets/img/menu/") && !old.equals(path)) oldPhotos.add(old);
                it.put("image", path);
                it.remove("__photo");
                newPhotos.add(new String[]{name, pending});
            }
        }
    }

    void published(final String summary) {
        new AlertDialog.Builder(this)
                .setTitle("تم النشر ✓")
                .setMessage("الموقع اتحدث دلوقتي.\n" + summary)
                .setPositiveButton("افتح الموقع", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { openSite(); }
                })
                .setNegativeButton("تمام", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { current.run(); }
                })
                .show();
    }

    void failed(String message) {
        new AlertDialog.Builder(this)
                .setTitle("مش اتنشر ✗")
                .setMessage(message + "\n\nمفيش حاجة اتغيرت على الموقع. التعديلات محفوظة على الموبايل.")
                .setPositiveButton("حاول تاني", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { publish(); }
                })
                .setNegativeButton("تمام", null)
                .show();
    }

    static byte[] utf8(String s) {
        try { return s.getBytes("UTF-8"); } catch (Exception e) { return s.getBytes(); }
    }

    /* ================= تحديث من الموقع ================= */

    void refreshQuietly() {
        final String key = store.key();
        if (key.isEmpty()) return;
        new Thread(new Runnable() {
            public void run() {
                try {
                    String site = Api.download("data/site.json", key);
                    String menu = Api.download("data/menu.json", key);
                    String offers = Api.download("data/offers.json", key);
                    String feasts = null;
                    try { feasts = Api.download("data/feasts.json", key); } catch (Exception ignored) { }
                    Model.load(site, menu, offers, feasts);
                    saveDraft();
                    ui.post(new Runnable() { public void run() { if (current != null) current.run(); } });
                } catch (Exception ignored) { }
            }
        }).start();
    }

    /* ================= تصدير الملف ================= */

    boolean copyToDownloads(File zip) {
        if (Build.VERSION.SDK_INT < 29) return false;
        InputStream in = null;
        OutputStream out = null;
        try {
            ContentValues v = new ContentValues();
            v.put(MediaStore.Downloads.DISPLAY_NAME, zip.getName());
            v.put(MediaStore.Downloads.MIME_TYPE, "application/zip");
            v.put(MediaStore.Downloads.IS_PENDING, 1);
            Uri target = getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (target == null) return false;
            in = new java.io.FileInputStream(zip);
            out = getContentResolver().openOutputStream(target);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            out.close();
            v.clear();
            v.put(MediaStore.Downloads.IS_PENDING, 0);
            getContentResolver().update(target, v, null, null);
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            Store.close(in);
            Store.close(out);
        }
    }

    void shareFile(final File zip, final boolean copied, String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message + (copied ? "\n\nاتحفظ في مجلد التنزيلات (Download)." : ""))
                .setPositiveButton("ابعت الملف", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) {
                        try {
                            Uri uri = Uri.parse("content://" + ExportProvider.AUTHORITY + "/" + zip.getName());
                            Intent i = new Intent(Intent.ACTION_SEND);
                            i.setType("application/zip");
                            i.putExtra(Intent.EXTRA_STREAM, uri);
                            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                            startActivity(Intent.createChooser(i, "ابعت الملف"));
                        } catch (Exception e) {
                            dialog("مش قادرين نفتح المشاركة", String.valueOf(e.getMessage()));
                        }
                    }
                })
                .setNegativeButton("تمام", null)
                .show();
    }
}
