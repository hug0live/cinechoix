package fr.cinechoix;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.*;
import android.widget.*;
import java.io.IOException;
import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.*;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

public final class MainActivity extends Activity {
    static Boolean layoutOverride;
    private static final int SAVE_BACKUP=701,OPEN_BACKUP=702;
    private static final int BG=0xff101725, PANEL=0xff1b2638, GOLD=0xffefcb85, WHITE=0xfff4f1eb, MUTED=0xffafbbcc;
    private static final String TRAILER_ACTION="▶  Bande-annonce";
    private static final android.text.method.ReplacementTransformationMethod PIN_MASK=new android.text.method.ReplacementTransformationMethod(){
        @Override protected char[] getOriginal(){return "0123456789".toCharArray();}
        @Override protected char[] getReplacement(){return "••••••••••".toCharArray();}
    };
    private static final int PRELOAD_COUNT=5;
    private final ExecutorService worker=Executors.newSingleThreadExecutor();
    private final ExecutorService refillWorker=Executors.newSingleThreadExecutor();
    private final android.util.LruCache<String,byte[]> artworkCache=new android.util.LruCache<String,byte[]>(24*1024*1024){
        @Override protected int sizeOf(String key,byte[] data){return data.length;}
    };
    private Catalogue refillCatalogue;
    private Future<?> refillJob;
    private boolean waitingForMovie, suggestionsExhausted;
    private int historyRevision;
    private final RemoteKeys keys=new RemoteKeys();
    private final Deque<Movie> ready=new ArrayDeque<>();
    private final Set<Integer> shown=new HashSet<>();
    private Prefs prefs;private Catalogue catalogue;private Suggestions suggestions;
    private Profiles profiles;private Profiles.Profile profile;private boolean profileChosen,chooserVisible;private String pendingFileProfile;
    private GoogleDrive drive;private GoogleSession googleSession;private AlertDialog googleLogin;
    private boolean restoreAfterGoogleLogin;
    private final android.os.Handler googleHandler=new android.os.Handler(android.os.Looper.getMainLooper());
    private Movie current;private Future<?> job;private int generation;private boolean busy,stopped;private final LinkedHashMap<Integer,Movie> undecidedMovies=new LinkedHashMap<>();
    private AlertDialog dialog;
    private LinearLayout root,header,body,actions,ratingRow,platforms,platformRatingRow,castRow;private TextView title,director,meta,summary,status,profileLabel,profileAvatar,trailerStatus,watchAction;private boolean watchAvailable;
    private android.animation.ObjectAnimator summaryScroll;private int summaryGeneration;
    private RatingGauge ratingGauge;
    private LinearLayout playbackBar;
    private TextView playbackTitle,trailerAction;
    private LinearLayout sharedCredit;
    private TextView sharedAvatar,sharedLabel;
    private ImageView poster,filmPoster;private Bitmap bitmap,filmPosterBitmap;
    private static final int[] PROFILE_COLORS={0xff3976a8,0xff9b5c9c,0xff327d70,0xffb87438,0xff5673a8};
    private final List<ImageView> castImages=new ArrayList<>();
    private Trailer trailer;
    private FrameLayout screen,media;private View artworkScrim;private TextView playButton;private int trailerWidth;

    static boolean usesPhoneLayout(int uiModeType,boolean hasLeanback){return uiModeType!=Configuration.UI_MODE_TYPE_TELEVISION && !hasLeanback;}
    static int phoneMediaWidth(int screenWidth,int horizontalPadding){return Math.round(Math.max(0,screenWidth-horizontalPadding)*.62f);}
    static int phonePosterWidth(int detailWidth){return Math.max(0,detailWidth/3);}
    private boolean phoneLayout(){
        if(layoutOverride!=null)return layoutOverride;
        int type=getResources().getConfiguration().uiMode&Configuration.UI_MODE_TYPE_MASK;
        return usesPhoneLayout(type,getPackageManager().hasSystemFeature(android.content.pm.PackageManager.FEATURE_LEANBACK));
    }
    private boolean compactPhoneLayout(){return phoneLayout() && getResources().getDisplayMetrics().heightPixels<=dp(500);}
    private boolean widePhoneLayout(){return phoneLayout() && getResources().getDisplayMetrics().widthPixels>=dp(900);}

    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        buildScreen();
        try{profiles=new Profiles(this);}catch(org.json.JSONException e){
            setStatus("Liste des profils illisible. Les données sont conservées.");return;
        }
        pendingFileProfile=saved==null?null:saved.getString("pendingFileProfile");
        Profiles.Profile restored=saved==null?null:profiles.find(saved.getString("profileId"));
        if(restored!=null && saved.getBoolean("profileChosen")
            && (!profiles.hasPin(restored) || restored.id.equals(getLastNonConfigurationInstance())))useProfile(restored,saved);
        else profilePicker(true);
    }
    @Override public Object onRetainNonConfigurationInstance(){return profile!=null && !chooserVisible?profile.id:null;}
    @Override public void onConfigurationChanged(Configuration next){super.onConfigurationChanged(next);if(phoneLayout())recreate();}
    private void useProfile(Profiles.Profile selected,Bundle saved){
        try{
            if(chooserVisible){buildScreen();chooserVisible=false;}
            Prefs nextPrefs=new Prefs(this,selected.id);profiles.select(selected.id);
            AlertDialog old=dialog;cancelGoogleLogin();trailer.clear();if(old!=null)old.dismiss();
            dialog=null;prefs=nextPrefs;profile=selected;profileChosen=true;
            googleSession=new GoogleSession(this,profile.id);drive=new GoogleDrive(BuildConfig.GOOGLE_CLIENT_ID,BuildConfig.GOOGLE_CLIENT_SECRET,profile.driveKey());
            catalogue=new Catalogue(prefs.token());current=null;shown.clear();resetEngine();
            showTitle("Quel film ce soir ?","");meta.setText("");ratingRow.setVisibility(View.GONE);platforms.removeAllViews();clearCast();showSummary("");releasePoster();
            String profileSettings="Ouvrir les réglages du profil "+profile.name;
            if(profileAvatar==null){
                profileLabel.setText("↑  ⚙ · "+profile.name);profileLabel.setContentDescription(profileSettings);
            }else{
                profileLabel.setText(profile.name);
                profileAvatar.setText(initials(profile.name));
                profileAvatar.setBackground(profileAvatarBackground(profiles.list().indexOf(profile)));
                ((View)profileLabel.getParent()).setContentDescription(profileSettings);
            }
            setStatus("");
        }catch(IOException|org.json.JSONException e){
            toast("Impossible d’ouvrir ce profil. Les données sont conservées.");root.post(()->profilePicker(!profileChosen));return;
        }
        if(saved!=null && restoreMovie(saved.getBundle("movie")))return;
        if(prefs.token().isEmpty())setStatus("Bienvenue. Appuyez sur "+settingsCue()+" pour configurer votre accès gratuit au catalogue.");
        else if(prefs.filters().providers.isEmpty())showPlatformPrompt();
        else next();
        if(saved==null && prefs.token().isEmpty())show(new AlertDialog.Builder(this)
            .setTitle("Retrouver vos réglages")
            .setMessage("Vous pouvez restaurer une sauvegarde Google Drive pour le profil « "+profile.name+" ».")
            .setPositiveButton("Restaurer depuis Drive",(d,w)->{if(googleSession.connected())listDrive();else connectGoogle(true);})
            .setNegativeButton("Continuer sans restaurer",null));
    }
    private void profilePicker(boolean startup){
        cancelSummaryScroll();
        chooserVisible=true;
        if(trailer!=null){trailer.clear();trailer.keepPreloaded(Collections.emptyList(),null);}
        actions.setVisibility(View.GONE);root.setBackgroundColor(BG);root.removeAllViews();root.setFocusable(false);root.setFocusableInTouchMode(false);root.setPadding(dp(72),dp(40),dp(72),dp(32));
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setGravity(Gravity.CENTER_VERTICAL);root.addView(page,new LinearLayout.LayoutParams(-1,-1));
        TextView brand=text("CINÉCHOIX",18,GOLD);brand.setLetterSpacing(.16f);page.addView(brand);
        TextView heading=text(profileGreeting(),36,WHITE);heading.setTypeface(null,Typeface.BOLD);heading.setPadding(0,dp(10),0,dp(6));page.addView(heading);
        TextView subtitle=text("Choisissez votre profil",18,MUTED);subtitle.setPadding(0,0,0,dp(34));page.addView(subtitle);
        LinearLayout cards=new LinearLayout(this);cards.setGravity(Gravity.CENTER);cards.setOrientation(LinearLayout.HORIZONTAL);page.addView(cards);
        List<Profiles.Profile> entries=profiles.list();
        for(int i=0;i<entries.size();i++){
            Profiles.Profile item=entries.get(i);LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);card.setPadding(dp(20),dp(20),dp(20),dp(16));card.setBackground(surface(PANEL,16));card.setFocusable(true);card.setClickable(true);
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(dp(174),dp(214));cp.setMargins(dp(10),0,dp(10),0);cards.addView(card,cp);
            TextView avatar=text(initials(item.name),38,WHITE);avatar.setTypeface(null,Typeface.BOLD);avatar.setGravity(Gravity.CENTER);avatar.setBackground(profileAvatarBackground(i));LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(dp(116),dp(116));ap.bottomMargin=dp(14);card.addView(avatar,ap);
            boolean locked=profiles.hasPin(item);
            TextView name=text(locked?"🔒 "+item.name:item.name,18,WHITE);name.setGravity(Gravity.CENTER);name.setSingleLine();name.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(name,new LinearLayout.LayoutParams(-1,-2));
            card.setOnClickListener(v->{
                if(locked)askProfilePin(item,()->useProfile(item,null));
                else useProfile(item,null);
            });card.setOnFocusChangeListener((v,focus)->card.setBackground(surface(focus?0xff33445d:PANEL,16)));
        }
        TextView add=text("＋",40,MUTED);add.setGravity(Gravity.CENTER);add.setBackground(surface(PANEL,100));add.setFocusable(true);add.setContentDescription("Créer un profil");LinearLayout.LayoutParams addp=new LinearLayout.LayoutParams(dp(92),dp(92));addp.setMargins(dp(20),0,0,0);cards.addView(add,addp);
        add.setOnClickListener(v->createProfile(startup));add.setOnFocusChangeListener((v,focus)->add.setBackground(surface(focus?0xff33445d:PANEL,100)));
        if(entries.isEmpty())add.requestFocus();else cards.getChildAt(0).requestFocus();
    }
    private EditText pinField(LinearLayout form,String label){
        EditText pin=field(form,label,"",InputType.TYPE_CLASS_NUMBER|InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        pin.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(4)});
        pin.setTransformationMethod(PIN_MASK);
        return pin;
    }
    private void askProfilePin(Profiles.Profile target,Runnable verified){
        LinearLayout content=form();EditText pin=pinField(content,"Code PIN à 4 chiffres");
        AlertDialog d=show(new AlertDialog.Builder(this).setTitle("Déverrouiller — "+target.name).setView(content)
            .setPositiveButton("Valider",null).setNegativeButton("Annuler",null));
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                if(!profiles.verifyPin(target,pin.getText().toString())){pin.setError("Code PIN incorrect.");return;}
                d.dismiss();verified.run();
            }catch(IOException e){pin.setError(e.getMessage());}
        });
        submitPinOnDone(pin,d);
    }
    private void profilePinSettings(Profiles.Profile target){
        LinearLayout content=form();
        EditText pin=pinField(content,"Nouveau code PIN"),confirmation=pinField(content,"Confirmer le code PIN");
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("Code PIN — "+target.name).setView(content)
            .setPositiveButton("Enregistrer",null).setNegativeButton("Annuler",null);
        if(profiles.hasPin(target))builder.setNeutralButton("Supprimer",null);
        AlertDialog d=show(builder);d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=pin.getText().toString();
            if(!Profiles.validPin(value)){pin.setError("Saisissez 4 chiffres.");return;}
            if(!value.contentEquals(confirmation.getText())){confirmation.setError("Les codes PIN doivent être identiques.");return;}
            saveProfilePin(target,value,d);
        });
        Button remove=d.getButton(AlertDialog.BUTTON_NEUTRAL);
        if(remove!=null)remove.setOnClickListener(v->saveProfilePin(target,"",d));
        submitPinOnDone(confirmation,d);
    }
    private void submitPinOnDone(EditText input,AlertDialog dialog){
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE);
        input.setOnEditorActionListener((v,action,event)->{
            if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_DONE)return false;
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick();return true;
        });
    }
    private void saveProfilePin(Profiles.Profile target,String pin,AlertDialog d){
        try{profiles.setPin(target,pin);d.dismiss();toast(pin.isEmpty()?"Code PIN supprimé":"Code PIN enregistré");}
        catch(IOException e){toast(e.getMessage());}
    }
    private GradientDrawable profileAvatarBackground(int index){return surface(PROFILE_COLORS[index%PROFILE_COLORS.length],100);}
    private String initials(String name){String[] parts=name.trim().split("\\s+");return parts.length>1?(parts[0].substring(0,1)+parts[1].substring(0,1)).toUpperCase(Locale.ROOT):name.substring(0,1).toUpperCase(Locale.ROOT);}
    private String profileGreeting(){
        int hour=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if(hour<5)return "Une séance de nuit ?";
        if(hour<12)return "Bonjour, qui regarde ?";
        if(hour<18)return "Bon après-midi, qui regarde ?";
        if(hour<23)return "Bonsoir, qui regarde ?";
        return "Une séance de nuit ?";
    }
    private void createProfile(boolean startup){
        LinearLayout content=form();EditText name=field(content,"Nom du profil","",InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(40)});
        AlertDialog create=show(new AlertDialog.Builder(this).setTitle("Créer un profil").setView(content)
            .setPositiveButton("Créer",null).setNegativeButton("Retour",(d,w)->profilePicker(startup)));
        create.setOnCancelListener(d->profilePicker(startup));
        create.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{Profiles.Profile added=profiles.create(name.getText().toString());useProfile(added,null);}
            catch(IOException e){name.setError(e.getMessage());name.requestFocus();}
        });name.requestFocus();
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private TextView text(String value,int sp,int color){
        TextView t=new TextView(this);t.setText(value);t.setTextSize(sp);t.setTextColor(color);t.setFontFeatureSettings("kern");return t;
    }
    private ImageView appLogo(){
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.cinechoix_logo);
        logo.setScaleType(ImageView.ScaleType.FIT_CENTER);logo.setContentDescription("Logo Cinéchoix");return logo;
    }
    private GradientDrawable surface(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
    private void setStatus(String value){status.setText(value);status.setVisibility(android.text.TextUtils.isEmpty(value)?View.GONE:View.VISIBLE);}
    private void buildScreen(){
        if(trailer!=null){trailer.close();releasePoster();}
        boolean phone=phoneLayout(),compact=compactPhoneLayout(),wide=widePhoneLayout();
        boolean shortTv=!phone && getResources().getDisplayMetrics().heightPixels<=dp(460);
        screen=new FrameLayout(this);screen.setBackgroundColor(BG);setContentView(screen);
        root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(phone?16:40),dp(compact?4:phone?10:18),dp(phone?16:40),dp(compact?4:phone?10:70));
        root.setFocusable(true);root.setFocusableInTouchMode(true);
        screen.addView(root,new FrameLayout.LayoutParams(-1,-1));
        header=new LinearLayout(this);header.setGravity(Gravity.CENTER_VERTICAL);header.setPadding(0,0,0,dp(compact?4:8));
        LinearLayout.LayoutParams logoParams=new LinearLayout.LayoutParams(dp(phone?30:34),dp(phone?30:34));logoParams.rightMargin=dp(8);header.addView(appLogo(),logoParams);
        TextView brand=text("CINÉCHOIX",21,phone?GOLD:WHITE);brand.setTypeface(null,Typeface.BOLD);brand.setLetterSpacing(.12f);brand.setGravity(Gravity.CENTER_VERTICAL);brand.setIncludeFontPadding(false);header.addView(brand,new LinearLayout.LayoutParams(dp(phone?145:168),dp(35)));
        header.addView(new Space(this),new LinearLayout.LayoutParams(0,1,1));
        actions=new LinearLayout(this);actions.setGravity(Gravity.CENTER);
        trailerAction=null;
        if(phone){
            action(actions,"Déjà vu",()->classify("seen"),false);action(actions,"Regarder",this::watch,true);action(actions,"Indécis",this::undecided,false);action(actions,"Pas intéressé",()->classify("rejected"),false);
            watchAction=(TextView)actions.getChildAt(1);
            int buttonWidth=dp(compact?78:wide?92:84);
            for(int i=0;i<actions.getChildCount();i++){
                TextView button=(TextView)actions.getChildAt(i);button.setTextSize(12);button.setPadding(dp(3),dp(5),dp(3),dp(5));
                if(button!=watchAction)button.setBackground(surface(0xff263349,17));
                LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)button.getLayoutParams();lp.width=buttonWidth;lp.height=dp(34);lp.leftMargin=dp(2);lp.rightMargin=dp(2);
            }
            header.addView(actions,new LinearLayout.LayoutParams(-2,dp(36)));
        }else{
            action(actions,"←  Déjà vu",()->classify("seen"),false);action(actions,"↑  Réglages",this::menu,false);
            action(actions,"↓  Indécis",this::undecided,false);action(actions,"→  Pas intéressé",()->classify("rejected"),false);
            action(actions,"OK  Regarder",this::watch,true);watchAction=(TextView)actions.getChildAt(4);
            action(actions,TRAILER_ACTION,()->{
                if(trailer.getVisibility()==View.VISIBLE)onBackPressed();
                else playTrailer();
            },false);
            trailerAction=(TextView)actions.getChildAt(actions.getChildCount()-1);
            for(int i=0;i<actions.getChildCount();i++){
                TextView button=(TextView)actions.getChildAt(i);button.setTextSize(14);button.setPadding(dp(3),0,dp(3),0);
                if(i<4){
                    android.text.SpannableString label=new android.text.SpannableString(button.getText());
                    label.setSpan(new android.text.style.ForegroundColorSpan(GOLD),0,1,android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    button.setText(label);
                }
                if(button!=watchAction)button.setBackground(null);
                LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)button.getLayoutParams();lp.width=0;lp.weight=1;lp.height=dp(32);
            }
            GradientDrawable bar=surface(0xd9121e30,16);bar.setStroke(dp(1),0x8092a5c1);actions.setBackground(bar);
        }
        profileLabel=text("",phone?14:16,MUTED);profileLabel.setSingleLine();profileLabel.setMaxWidth(dp(phone?125:200));profileLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        profileAvatar=null;
        if(phone){
            profileLabel.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);profileLabel.setOnClickListener(v->menu());
            LinearLayout.LayoutParams profileParams=new LinearLayout.LayoutParams(-2,-2);profileParams.leftMargin=dp(8);header.addView(profileLabel,profileParams);
        }else{
            LinearLayout badge=new LinearLayout(this);badge.setGravity(Gravity.CENTER_VERTICAL);
            badge.setBackground(surface(0xb3162235,18));badge.setPadding(dp(12),dp(4),dp(4),dp(4));badge.setOnClickListener(v->menu());
            badge.addView(profileLabel);
            profileAvatar=text("",14,WHITE);profileAvatar.setGravity(Gravity.CENTER);profileAvatar.setTypeface(null,Typeface.BOLD);
            profileAvatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams avatarParams=new LinearLayout.LayoutParams(dp(30),dp(30));avatarParams.leftMargin=dp(8);badge.addView(profileAvatar,avatarParams);
            header.addView(badge,new LinearLayout.LayoutParams(-2,-2));
        }
        root.addView(header);
        status=text("",14,MUTED);status.setPadding(0,dp(4),0,dp(10));status.setVisibility(View.GONE);root.addView(status);
        body=new LinearLayout(this);body.setOrientation(LinearLayout.VERTICAL);
        if(phone)body.setPadding(dp(10),dp(compact?4:8),dp(10),dp(compact?4:8));
        root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        poster=new ImageView(this);poster.setScaleType(ImageView.ScaleType.CENTER_CROP);poster.setContentDescription("Affiche du film");
        screen.addView(poster,0,new FrameLayout.LayoutParams(-1,-1));
        artworkScrim=new View(this);
        artworkScrim.setBackground(new GradientDrawable(phone?GradientDrawable.Orientation.RIGHT_LEFT:GradientDrawable.Orientation.LEFT_RIGHT,new int[]{0xf2081425,0xcf081425,0x28081425}));
        screen.addView(artworkScrim,1,new FrameLayout.LayoutParams(-1,-1));
        LinearLayout topRow=new LinearLayout(this);topRow.setGravity(Gravity.CENTER_VERTICAL);body.addView(topRow,new LinearLayout.LayoutParams(-1,0,1));
        media=new FrameLayout(this);
        LinearLayout detail=new LinearLayout(this);detail.setOrientation(LinearLayout.VERTICAL);
        if(phone){
            trailerWidth=phoneMediaWidth(getResources().getDisplayMetrics().widthPixels,dp(52));
            topRow.addView(media,new LinearLayout.LayoutParams(trailerWidth,-1));
            detail.setPadding(dp(14),0,0,0);topRow.addView(detail,new LinearLayout.LayoutParams(0,-1,1));
        }else{
            detail.setPadding(0,dp(shortTv?3:12),0,0);
            topRow.addView(detail,new LinearLayout.LayoutParams(0,-1,1));
            topRow.addView(media,new LinearLayout.LayoutParams(0,-1,1));
        }
        playButton=null;
        if(phone){
            TextView play=text("▶",21,WHITE);play.setGravity(Gravity.CENTER);play.setIncludeFontPadding(false);
            GradientDrawable circle=surface(0xa6101725,100);circle.setStroke(dp(2),WHITE);play.setBackground(circle);
            play.setContentDescription("Lancer la bande-annonce");play.setOnClickListener(v->playTrailer());play.setVisibility(View.GONE);
            media.addView(play,new FrameLayout.LayoutParams(dp(48),dp(48),Gravity.CENTER));playButton=play;
        }

        int align=phone?Gravity.CENTER_HORIZONTAL:Gravity.START;
        title=text("Quel film ce soir ?",phone?27:shortTv?36:50,WHITE);title.setTypeface(null,Typeface.BOLD);title.setGravity(align);title.setMaxLines(2);
        title.setAutoSizeTextTypeUniformWithConfiguration(compact?10:phone?11:18,phone?27:shortTv?36:50,1,android.util.TypedValue.COMPLEX_UNIT_SP);detail.addView(title,new LinearLayout.LayoutParams(-1,-2));
        sharedCredit=new LinearLayout(this);sharedCredit.setGravity(align|Gravity.CENTER_VERTICAL);sharedCredit.setVisibility(View.GONE);
        sharedAvatar=text("",12,WHITE);sharedAvatar.setGravity(Gravity.CENTER);sharedAvatar.setTypeface(null,Typeface.BOLD);
        sharedAvatar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams sharedAvatarParams=new LinearLayout.LayoutParams(dp(24),dp(24));sharedAvatarParams.rightMargin=dp(6);
        sharedCredit.addView(sharedAvatar,sharedAvatarParams);
        sharedLabel=text("",compact?11:phone?12:15,GOLD);sharedLabel.setSingleLine();sharedLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        sharedCredit.addView(sharedLabel,new LinearLayout.LayoutParams(-2,-2));detail.addView(sharedCredit,new LinearLayout.LayoutParams(-1,-2));
        director=text("",compact?11:phone?12:15,MUTED);director.setGravity(align);director.setMaxLines(2);director.setEllipsize(android.text.TextUtils.TruncateAt.END);director.setVisibility(View.GONE);detail.addView(director,new LinearLayout.LayoutParams(-1,-2));
        meta=text("",compact?12:phone?14:16,MUTED);meta.setGravity(align);meta.setMaxLines(2);meta.setEllipsize(android.text.TextUtils.TruncateAt.END);meta.setPadding(0,dp(compact?2:5),0,dp(compact?4:8));detail.addView(meta,new LinearLayout.LayoutParams(-1,-2));
        platforms=new LinearLayout(this);platforms.setGravity(Gravity.CENTER_VERTICAL);
        int gaugeSize=dp(compact?30:phone?34:56);ratingRow=new LinearLayout(this);ratingRow.setGravity(Gravity.CENTER);ratingRow.setVisibility(View.GONE);
        if(phone){
            FrameLayout.LayoutParams platformParams=new FrameLayout.LayoutParams(-2,-2,Gravity.START|Gravity.BOTTOM);platformParams.setMargins(dp(10),dp(10),dp(10),dp(10));media.addView(platforms,platformParams);
            FrameLayout.LayoutParams ratingParams=new FrameLayout.LayoutParams(gaugeSize,gaugeSize,Gravity.START|Gravity.TOP);ratingParams.setMargins(dp(10),dp(10),dp(10),dp(10));media.addView(ratingRow,ratingParams);
        }else{
            platformRatingRow=new LinearLayout(this);platformRatingRow.setGravity(Gravity.CENTER_VERTICAL);detail.addView(platformRatingRow,new LinearLayout.LayoutParams(-1,-2));
            LinearLayout.LayoutParams ratingParams=new LinearLayout.LayoutParams(gaugeSize,gaugeSize);ratingParams.rightMargin=dp(12);platformRatingRow.addView(ratingRow,ratingParams);
            platformRatingRow.addView(platforms,new LinearLayout.LayoutParams(-2,-2));
        }
        ratingGauge=new RatingGauge(this);ratingRow.addView(ratingGauge,new LinearLayout.LayoutParams(-1,-1));
        castRow=new LinearLayout(this);castRow.setGravity(phone?Gravity.CENTER:Gravity.START);castRow.setVisibility(View.GONE);
        if(phone){
            detail.addView(castRow,new LinearLayout.LayoutParams(-1,-2));
            View divider=new View(this);divider.setBackgroundColor(0xff33445d);detail.addView(divider,new LinearLayout.LayoutParams(-1,dp(1)));
        }
        summary=text("",compact?10:phone?12:shortTv?14:17,WHITE);summary.setPadding(0,dp(compact?4:phone?7:10),0,0);summary.setMaxLines(Integer.MAX_VALUE);summary.setVerticalFadingEdgeEnabled(true);summary.setFadingEdgeLength(dp(20));detail.addView(summary,new LinearLayout.LayoutParams(-1,0,1));
        filmPoster=null;
        if(!phone){
            LinearLayout column=new LinearLayout(this);column.setOrientation(LinearLayout.VERTICAL);column.setGravity(Gravity.CENTER_HORIZONTAL);
            filmPoster=new ImageView(this);filmPoster.setScaleType(ImageView.ScaleType.FIT_CENTER);filmPoster.setContentDescription("Affiche originale du film");filmPoster.setVisibility(View.GONE);
            LinearLayout.LayoutParams posterParams=new LinearLayout.LayoutParams(dp(shortTv?132:190),0,1);posterParams.setMargins(0,dp(10),0,dp(10));
            column.addView(filmPoster,posterParams);column.addView(castRow,new LinearLayout.LayoutParams(-2,-2));
            media.addView(column,new FrameLayout.LayoutParams(-2,-1,Gravity.END|Gravity.BOTTOM));
        }

        trailer=new Trailer(this,this::trailerLayout,this::showTrailerStatus,movie->{if(movie==current)updateTrailerAction();});
        screen.addView(trailer,new FrameLayout.LayoutParams(-1,-1));
        trailerStatus=text("",phone?11:13,WHITE);trailerStatus.setGravity(Gravity.CENTER);trailerStatus.setPadding(dp(10),dp(6),dp(10),dp(6));trailerStatus.setBackground(surface(0xdd101725,18));trailerStatus.setVisibility(View.GONE);
        FrameLayout.LayoutParams trailerStatusParams=new FrameLayout.LayoutParams(-2,-2,Gravity.END|Gravity.BOTTOM);trailerStatusParams.setMargins(dp(10),0,dp(phone?14:40),dp(phone?14:62));screen.addView(trailerStatus,trailerStatusParams);
        if(!phone)screen.addView(actions,bottomActions(false));
        playbackBar=new LinearLayout(this);playbackBar.setGravity(Gravity.CENTER_VERTICAL);
        playbackBar.setBackground(surface(0x99101725,16));playbackBar.setVisibility(View.GONE);
        int logoSize=dp(phone?18:22);
        LinearLayout.LayoutParams playbackLogoParams=new LinearLayout.LayoutParams(logoSize,logoSize);
        playbackLogoParams.leftMargin=dp(phone?6:12);playbackLogoParams.rightMargin=dp(phone?4:8);
        playbackBar.addView(appLogo(),playbackLogoParams);
        FrameLayout.LayoutParams playbackParams=bottomActions(phone);playbackParams.height=dp(36);
        screen.addView(playbackBar,playbackParams);
        playbackTitle=text("",phone?13:16,WHITE);playbackTitle.setMaxLines(2);playbackTitle.setVisibility(View.GONE);
        playbackTitle.setEllipsize(android.text.TextUtils.TruncateAt.END);
        playbackTitle.setBackground(surface(0x99101725,12));
        playbackTitle.setPadding(dp(12),dp(5),dp(12),dp(5));
        FrameLayout.LayoutParams playbackTitleParams=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.START);
        playbackTitleParams.setMargins(dp(phone?12:40),dp(phone?8:14),dp(phone?12:40),0);
        screen.addView(playbackTitle,playbackTitleParams);
        root.requestFocus();
    }
    private FrameLayout.LayoutParams bottomActions(boolean phone){
        FrameLayout.LayoutParams params=new FrameLayout.LayoutParams(phone?-2:-1,dp(phone?36:44),phone?Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL:Gravity.BOTTOM);
        params.setMargins(dp(phone?12:40),0,dp(phone?12:40),dp(phone?8:14));return params;
    }
    private void trailerLayout(boolean playing){
        if(playing==(root.getVisibility()==View.INVISIBLE))return;
        boolean phone=phoneLayout();
        root.setVisibility(playing?View.INVISIBLE:View.VISIBLE);poster.setVisibility(playing?View.GONE:View.VISIBLE);
        artworkScrim.setVisibility(playing?View.GONE:View.VISIBLE);
        ((ViewGroup)actions.getParent()).removeView(actions);
        playbackTitle.setVisibility(playing?View.VISIBLE:View.GONE);
        if(trailerAction!=null)trailerAction.setText(playing?"↩  Retour":TRAILER_ACTION);
        if(playing){
            playbackTitle.setText(current==null?"":current.title);
            playbackBar.addView(actions,new LinearLayout.LayoutParams(phone?-2:0,-1,phone?0:1));
            playbackBar.setVisibility(View.VISIBLE);actions.setBackground(null);
        }else{
            playbackBar.setVisibility(View.GONE);
            if(phone)header.addView(actions,header.indexOfChild(profileLabel),new LinearLayout.LayoutParams(-2,dp(36)));
            else{
                screen.addView(actions,bottomActions(false));
                GradientDrawable bar=surface(0xd9121e30,16);bar.setStroke(dp(1),0x8092a5c1);actions.setBackground(bar);
            }
        }
        for(int i=0;i<actions.getChildCount();i++){
            TextView button=(TextView)actions.getChildAt(i);
            if(button!=watchAction)button.setBackground(playing || !phone?null:surface(0xff263349,17));
        }
        styleWatchAction(playing);
        if(playing){
            cancelSummaryScroll();
            getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }else{
            getWindow().getDecorView().setSystemUiVisibility(0);
            root.requestFocus();
            if(current!=null)showSummary(current.overview.isEmpty()?"Résumé français non disponible.":current.overview);
        }
    }
    private void styleWatchAction(boolean playing){
        watchAction.setTextColor(watchAvailable?(playing?WHITE:BG):MUTED);
        watchAction.setBackground(playing?null:surface(watchAvailable?GOLD:0xff263349,17));
    }
    private void playTrailer(){if(current!=null && !current.trailerUnavailable() && !chooserVisible && dialog==null)trailer.load(current);}
    private void updateTrailerAction(){
        boolean unavailable=current!=null && current.trailerUnavailable();
        for(TextView button:new TextView[]{trailerAction,playButton}){
            if(button==null)continue;
            int flags=button.getPaintFlags();
            int strike=android.graphics.Paint.STRIKE_THRU_TEXT_FLAG;
            button.setPaintFlags(unavailable?flags|strike:flags&~strike);
            button.setEnabled(current!=null && !unavailable);
            button.setAlpha(unavailable?.5f:1f);
            button.setContentDescription(unavailable?"Bande-annonce indisponible":button==playButton?"Lancer la bande-annonce":null);
        }
    }
    @Override public void onBackPressed(){if(trailer.hasRequest())trailer.clear();else super.onBackPressed();}
    private void showTrailerStatus(String value){trailerStatus.setText(value);trailerStatus.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);}
    private void cancelSummaryScroll(){
        summaryGeneration++;if(summaryScroll!=null){summaryScroll.cancel();summaryScroll=null;}if(summary!=null)summary.scrollTo(0,0);
    }
    private void showSummary(String value){
        cancelSummaryScroll();int ticket=summaryGeneration;summary.setText(value);
        summary.post(()->{
            if(ticket!=summaryGeneration || summary.getLayout()==null)return;
            int visible=summary.getHeight()-summary.getCompoundPaddingTop()-summary.getCompoundPaddingBottom();
            int distance=summary.getLayout().getHeight()-visible;if(distance<=0)return;
            android.animation.ObjectAnimator scroll=android.animation.ObjectAnimator.ofInt(summary,"scrollY",0,distance);
            scroll.setStartDelay(15000);scroll.setDuration(Math.max(1000,Math.round(distance*1000f/Math.max(1,dp(8)))));
            scroll.setInterpolator(new android.view.animation.LinearInterpolator());summaryScroll=scroll;scroll.start();
        });
    }
    private void action(LinearLayout row,String label,Runnable click,boolean primary){
        TextView b=text(label,13,primary?BG:WHITE);b.setGravity(Gravity.CENTER);b.setSingleLine();b.setPadding(dp(11),dp(5),dp(11),dp(5));
        b.setBackground(surface(primary?GOLD:PANEL,17));b.setOnClickListener(v->click.run());
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-2,dp(34));lp.setMargins(dp(4),0,dp(4),0);row.addView(b,lp);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event){
        int code=event.getKeyCode();
        if(event.getAction()==KeyEvent.ACTION_UP){keys.up(code);return super.dispatchKeyEvent(event);}
        if(chooserVisible || dialog!=null && dialog.isShowing() || prefs==null)return super.dispatchKeyEvent(event);
        boolean replay=code==KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || code==KeyEvent.KEYCODE_MEDIA_PLAY || code==KeyEvent.KEYCODE_MEDIA_PAUSE;
        boolean handled=code==KeyEvent.KEYCODE_DPAD_LEFT || code==KeyEvent.KEYCODE_DPAD_RIGHT || code==KeyEvent.KEYCODE_DPAD_UP || code==KeyEvent.KEYCODE_DPAD_DOWN || code==KeyEvent.KEYCODE_DPAD_CENTER || code==KeyEvent.KEYCODE_ENTER || code==KeyEvent.KEYCODE_NUMPAD_ENTER || replay;
        if(!handled)return super.dispatchKeyEvent(event);
        if(!keys.down(code,event.getRepeatCount()))return true;
        if(code==KeyEvent.KEYCODE_DPAD_UP){menu();return true;}
        if(replay){playTrailer();return true;}
        if(busy)return true;
        if(code==KeyEvent.KEYCODE_DPAD_LEFT)classify("seen");
        else if(code==KeyEvent.KEYCODE_DPAD_RIGHT)classify("rejected");
        else if(code==KeyEvent.KEYCODE_DPAD_DOWN)undecided();
        else watch();
        return true;
    }
    private void cancelJob(){generation++;if(job!=null)job.cancel(true);job=null;if(catalogue!=null)catalogue.cancel();if(drive!=null)drive.cancel();busy=false;}
    private interface Task<T>{T run(Catalogue api)throws Exception;}
    private interface Result<T>{void accept(T value);}
    private <T> void run(String message,Task<T> task,Result<T> result){
        cancelJob();int ticket=generation;Catalogue api=catalogue;busy=true;setStatus(message);
        job=worker.submit(()->{
            try{T value=task.run(api);runOnUiThread(()->{if(ticket!=generation || stopped)return;busy=false;setStatus("");result.accept(value);prefill();});}
            catch(Exception e){runOnUiThread(()->{
                if(ticket!=generation || stopped)return;busy=false;
                prefill();
                setStatus(e instanceof IOException?e.getMessage():"Impossible de charger le catalogue. Réessayez.");
                if(dialog==null)root.requestFocus();
            });}
        });
    }
    private void resetEngine(){
        stopRefill();ready.clear();waitingForMovie=false;suggestionsExhausted=false;
        refillCatalogue=new Catalogue(prefs.token());suggestions=new Suggestions(refillCatalogue,prefs.history,profiles.sharedWith(profile));
    }
    private void stopRefill(){
        if(refillJob!=null){refillJob.cancel(true);refillJob=null;}
        if(refillCatalogue!=null)refillCatalogue.cancel();
        trailer.keepPreloaded(Collections.emptyList(),null);
    }
    private void updateSuggestions(){
        History history=new History();history.entries.putAll(prefs.history.entries);
        Suggestions engine=suggestions;refillWorker.execute(()->engine.update(history));
        historyRevision++;suggestionsExhausted=false;sortReady();prefill();
    }
    private void sortReady(){
        Set<Integer> hidden=prefs.history.excluded();hidden.addAll(prefs.history.liked().keySet());
        ready.removeIf(m->hidden.contains(m.id));
        List<Movie> sorted=new ArrayList<>(ready);
        sorted.sort(new Suggestions(null,prefs.history).ranking());ready.clear();ready.addAll(sorted);
    }
    private void restart(){
        cancelJob();trailer.clear();current=null;shown.clear();resetEngine();
        showTitle("Quel film ce soir ?","");meta.setText("");ratingRow.setVisibility(View.GONE);platforms.removeAllViews();clearCast();
        showSummary("Choisissez vos plateformes et vos critères dans le menu "+settingsCue()+".");releasePoster();next();
    }
    private String settingsCue(){return phoneLayout()?"↑  ⚙":"↑";}
    private void showTitle(String value,String directors){
        title.setText(value);
        Profiles.Profile sender=current==null?null:profiles.find(current.sharedBy);
        sharedCredit.setVisibility(sender==null?View.GONE:View.VISIBLE);
        if(sender!=null){
            sharedAvatar.setText(initials(sender.name));
            sharedAvatar.setBackground(profileAvatarBackground(profiles.list().indexOf(sender)));
            sharedLabel.setText("Aimé par "+sender.name);
        }
        if(playButton!=null)playButton.setVisibility(current==null?View.GONE:View.VISIBLE);
        updateTrailerAction();
        director.setText(directors.isEmpty()?"":"Réalisation : "+directors);
        director.setVisibility(directors.isEmpty()?View.GONE:View.VISIBLE);
    }
    private void showPlatformPrompt(){showTitle("Pour commencer, choisissez vos plateformes","");showSummary("Ouvrez Réglages "+settingsCue()+", puis Plateformes.");setStatus("");}
    private boolean configured(){
        if(prefs==null)return false;
        if(prefs.token().isEmpty()){setStatus("Appuyez sur "+settingsCue()+" puis Réglages pour configurer le jeton TMDB gratuit.");return false;}
        if(prefs.filters().providers.isEmpty()){showPlatformPrompt();return false;}
        return true;
    }
    private void next(){
        if(busy || !configured())return;
        trailer.clear();
        current=null;
        if(!ready.isEmpty()){waitingForMovie=false;display(ready.remove());prefill();return;}
        waitingForMovie=true;
        showTitle("À la recherche de votre prochain film…","");showSummary("");platforms.removeAllViews();meta.setText("");ratingRow.setVisibility(View.GONE);clearCast();releasePoster();
        prefill();
    }
    private void prefill(){
        if(stopped || chooserVisible || prefs==null || prefs.token().isEmpty() || prefs.filters().providers.isEmpty())return;
        trailer.keepPreloaded(ready,current);
        if(refillJob!=null)return;
        if(waitingForMovie && !ready.isEmpty() && (ready.peek().sharedBy!=null || !shown.isEmpty()) && dialog==null && !busy){
            deliverPreloaded();return;
        }
        int count=PRELOAD_COUNT-ready.size();
        if(count<=0 || suggestionsExhausted){deliverPreloaded();return;}
        Movie.Filters f=prefs.filters();Set<Integer> excluded=prefs.history.excluded();excluded.addAll(shown);Suggestions engine=suggestions;
        int revision=historyRevision;Catalogue api=refillCatalogue;boolean showFilmPoster=filmPoster!=null;
        refillJob=refillWorker.submit(()->{
            try{
                List<Movie> movies=engine.next(f,excluded,LocalDate.now().toString(),count);
                for(Movie movie:movies){
                    if(Thread.currentThread().isInterrupted())break;
                    byte[] cover=artwork("backdrop",movie.backdrop,api::backdrop);
                    if(showFilmPoster || cover.length==0)artwork("poster",movie.poster,api::poster);
                    for(Movie.Actor actor:movie.cast)artwork("profile",actor.photo,api::profile);
                }
                engine.acknowledge();boolean exhausted=engine.exhausted();
                runOnUiThread(()->{
                    if(engine!=suggestions)return;
                    refillJob=null;
                    Set<Integer> hidden=prefs.history.excluded();hidden.addAll(prefs.history.liked().keySet());
                    for(Movie movie:movies)if(!hidden.contains(movie.id) && !shown.contains(movie.id))ready.addLast(movie);
                    if(waitingForMovie || revision!=historyRevision)sortReady();
                    suggestionsExhausted=exhausted && revision==historyRevision;
                    prefill();
                });
            }catch(IOException e){runOnUiThread(()->{
                if(engine!=suggestions)return;
                refillJob=null;
                if(stopped || !waitingForMovie)return;
                if(!ready.isEmpty()){display(ready.remove());trailer.keepPreloaded(ready,current);}
                else{showTitle("Pas encore de proposition","");setStatus(e.getMessage());}
                waitingForMovie=false;
            });}
        });
    }
    private void deliverPreloaded(){
        if(!waitingForMovie || dialog!=null || busy)return;
        waitingForMovie=false;
        if(!ready.isEmpty()){display(ready.remove());prefill();return;}
        showTitle("Pas encore de proposition","");
        showSummary("Les résultats disponibles ont été parcourus. Modifiez vos critères ou vos plateformes avec "+settingsCue()+".");
        setStatus("Recherche terminée pour cette sélection.");
    }
    private Set<Platform.Service> selectedServices(){Set<Platform.Service> selected=EnumSet.noneOf(Platform.Service.class);for(int id:prefs.filters().providers){Platform.Service service=Platform.service(id);if(service!=null)selected.add(service);}return selected;}
    private void display(Movie m){
        trailer.clear();current=m;shown.add(m.id);showTitle(m.title,m.directors);
        meta.setText(m.release.substring(0,4)+(m.runtime>0?"  ·  "+m.runtime+" min":"")+(m.genreLabels.isEmpty()?"":"  ·  "+String.join(", ",m.genreLabels)));
        boolean rated=m.votes>0 && m.rating>=0 && m.rating<=10;
        ratingRow.setVisibility(View.VISIBLE);ratingGauge.setScore(rated?m.rating:Double.NaN);
        ratingGauge.setContentDescription(rated
            ?String.format(Locale.FRENCH,"Spectateurs TMDB : %.1f/10 · %d vote%s",m.rating,m.votes,m.votes==1?"":"s")
            :"Spectateurs TMDB : note indisponible");
        showSummary(m.overview.isEmpty()?"Résumé français non disponible.":m.overview);
        platforms.removeAllViews();Set<Platform.Service> selectedServices=selectedServices(),shownServices=EnumSet.noneOf(Platform.Service.class);watchAvailable=false;
        for(Movie.Provider p:m.providers)if(selectedServices.contains(Platform.service(p.id))){
            Platform.Service service=Platform.service(p.id);if(service==null)continue;watchAvailable=true;if(!shownServices.add(service))continue;
            FrameLayout badge=new FrameLayout(this);badge.setBackground(surface(0xff263349,10));badge.setPadding(dp(6),dp(6),dp(6),dp(6));badge.setContentDescription(service.label);
            ImageView logo=new ImageView(this);logo.setImageResource(service.logo);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);logo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);badge.addView(logo,new FrameLayout.LayoutParams(-1,-1));
            int side=dp(compactPhoneLayout()?34:42);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(side,side);lp.rightMargin=dp(compactPhoneLayout()?3:6);platforms.addView(badge,lp);
        }
        if(!watchAvailable){TextView unavailable=text("Indisponible sur vos plateformes",phoneLayout()?11:13,MUTED);unavailable.setPadding(dp(9),dp(6),dp(9),dp(6));unavailable.setBackground(surface(0xff263349,10));platforms.addView(unavailable);}
        watchAction.setEnabled(watchAvailable);watchAction.setFocusable(watchAvailable);styleWatchAction(false);
        if(phoneLayout() && platforms.getChildCount()>0)((LinearLayout.LayoutParams)platforms.getChildAt(platforms.getChildCount()-1).getLayoutParams()).rightMargin=0;
        showCast(m);setStatus("");releasePoster();loadArtwork(m);
    }
    private void clearCast(){castRow.removeAllViews();castImages.clear();castRow.setVisibility(View.GONE);}
    private void showCast(Movie m){
        clearCast();if(m.cast.isEmpty())return;castRow.setVisibility(View.VISIBLE);
        boolean phone=phoneLayout(),compact=compactPhoneLayout(),tight=phone && (compact || getResources().getDisplayMetrics().widthPixels<dp(1000));
        int infoWidth=getResources().getDisplayMetrics().widthPixels-dp(52)-trailerWidth-dp(14);
        int phoneCardWidth=Math.max(dp(34),Math.min(dp(tight?52:68),(infoWidth-dp(12))/4));
        for(int i=0;i<m.cast.size();i++){Movie.Actor actor=m.cast.get(i);
            LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);card.setPadding(dp(2),dp(2),dp(2),0);
            ImageView photo=new ImageView(this);photo.setScaleType(ImageView.ScaleType.CENTER_CROP);photo.setBackground(surface(0xff263349,8));photo.setClipToOutline(true);photo.setContentDescription(actor.name);card.addView(photo,new LinearLayout.LayoutParams(dp(tight?34:44),dp(tight?46:60)));
            TextView name=text(actor.name,tight?10:12,MUTED);name.setGravity(Gravity.CENTER);name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(-1,phone?dp(tight?28:34):-2);np.topMargin=dp(tight?1:3);card.addView(name,np);
            LinearLayout.LayoutParams cardParams=phone?new LinearLayout.LayoutParams(phoneCardWidth,-2):new LinearLayout.LayoutParams(dp(64),-2);if(phone && i<m.cast.size()-1)cardParams.rightMargin=dp(4);castRow.addView(card,cardParams);castImages.add(photo);
        }
    }
    private void loadArtwork(Movie m){
        cancelJob();int ticket=generation;Catalogue api=catalogue;List<ImageView> targets=new ArrayList<>(castImages);boolean showFilmPoster=filmPoster!=null;
        job=worker.submit(()->{
            Bitmap cover=decodeImage(artwork("backdrop",m.backdrop,api::backdrop),1920,1080);
            Bitmap portrait=null;
            if(showFilmPoster || cover==null)portrait=decodeImage(artwork("poster",m.poster,api::poster),1024,2048);
            Bitmap image=cover==null?portrait:cover,posterImage=portrait;
            if(image!=null){
                root.post(()->{
                    if(stopped || ticket!=generation || current!=m){
                        image.recycle();if(posterImage!=null && posterImage!=image)posterImage.recycle();return;
                    }
                    bitmap=image;poster.setImageBitmap(image);
                    if(filmPoster!=null && posterImage!=null){
                        filmPosterBitmap=posterImage;filmPoster.setImageBitmap(posterImage);filmPoster.setVisibility(View.VISIBLE);
                    }
                });
            }
            for(int i=0;i<m.cast.size() && i<targets.size();i++){
                Bitmap photo=decodeImage(artwork("profile",m.cast.get(i).photo,api::profile),512,1024);
                if(photo==null)continue;Bitmap actorImage=photo;ImageView target=targets.get(i);
                root.post(()->{if(stopped || ticket!=generation || current!=m || target.getParent()==null){actorImage.recycle();return;}target.setImageBitmap(actorImage);});
            }
        });
    }
    private interface ArtworkDownload{byte[] get(String path)throws IOException;}
    private byte[] artwork(String kind,String path,ArtworkDownload download){
        if(path.isEmpty() || Thread.currentThread().isInterrupted())return new byte[0];
        String key=kind+path;byte[] cached=artworkCache.get(key);
        if(cached!=null)return cached;
        try{
            byte[] data=download.get(path);if(data.length>0)artworkCache.put(key,data);return data;
        }catch(IOException ignored){return new byte[0];}
    }
    private Bitmap decodeImage(byte[] bytes,int maxWidth,int maxHeight){
        if(bytes.length==0)return null;BitmapFactory.Options options=new BitmapFactory.Options();options.inPreferredConfig=Bitmap.Config.RGB_565;options.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        if(options.outWidth<=0 || options.outHeight<=0 || options.outWidth>maxWidth || options.outHeight>maxHeight)return null;options.inJustDecodeBounds=false;return BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
    }
    private void releasePoster(){
        poster.setImageDrawable(null);
        if(filmPoster!=null){filmPoster.setImageDrawable(null);filmPoster.setVisibility(View.GONE);}
        if(filmPosterBitmap!=null && filmPosterBitmap!=bitmap)filmPosterBitmap.recycle();
        filmPosterBitmap=null;
        if(bitmap!=null){bitmap.recycle();bitmap=null;}
    }
    private interface Change{void apply();}
    private boolean changeHistory(Change change){
        String previous=prefs.history.encode();
        try{change.apply();prefs.history();return true;}
        catch(IOException e){try{prefs.history=new History(previous);}catch(org.json.JSONException impossible){throw new IllegalStateException(impossible);}setStatus(e.getMessage());return false;}
    }
    private void classify(String state){
        if(busy || current==null)return;Movie m=current;
        AlertDialog confirmation;
        if(state.equals("seen")){
            final int[] answer={2};
            confirmation=show(new AlertDialog.Builder(this).setTitle("Déjà vu — Avez-vous aimé ce film ?")
                .setSingleChoiceItems(new String[]{"Oui","Non","Pas d’avis"},answer[0],(d,which)->{
                    answer[0]=which;((AlertDialog)d).getButton(AlertDialog.BUTTON_POSITIVE).requestFocusFromTouch();
                })
            .setPositiveButton("Valider",(d,w)->seen(m,answer[0])).setNegativeButton("Annuler",null));
        }else confirmation=show(new AlertDialog.Builder(this).setTitle("Pas intéressé")
            .setMessage("Ne plus proposer « "+m.title+" » ?")
            .setPositiveButton("Valider",(d,w)->{if(changeHistory(()->prefs.history.classify(m,state,null))){undecidedMovies.remove(m.id);updateSuggestions();next();}})
            .setNegativeButton("Annuler",null));
        Button validate=confirmation.getButton(AlertDialog.BUTTON_POSITIVE);
        validate.post(validate::requestFocusFromTouch);
    }
    private void seen(Movie movie,int answer){
        Boolean opinion=answer==2?null:answer==0;
        if(changeHistory(()->prefs.history.classify(movie,"seen",opinion))){
            undecidedMovies.remove(movie.id);updateSuggestions();
            if(!Boolean.TRUE.equals(opinion) || profile.id.equals("default")){next();return;}
            Profiles.Profile sender=profile;
            show(new AlertDialog.Builder(this).setTitle("Proposer ce film aux autres profils ?")
                .setMessage(movie.title)
                .setPositiveButton("Proposer",(d,w)->{
                    try{profiles.share(sender,movie.id);}catch(IOException e){toast(e.getMessage());}
                }).setNegativeButton("Non merci",null),this::next);
        }
    }
    private void undecided(){if(current!=null){undecidedMovies.remove(current.id);undecidedMovies.put(current.id,current);next();}}
    private void showUndecided(){if(undecidedMovies.isEmpty()){toast("Aucun film indécis cette session");return;}List<Movie> movies=new ArrayList<>(undecidedMovies.values());Collections.reverse(movies);showSearchResults("Films indécis de cette session",movies);}
    private void like(Movie movie){
        if(changeHistory(()->prefs.history.like(movie))){updateSuggestions();toast("Ajouté aux films aimés");}
    }
    private AlertDialog show(AlertDialog.Builder builder){
        return show(builder,()->{});
    }
    private AlertDialog show(AlertDialog.Builder builder,Runnable cleanup){
        trailer.pause();AlertDialog d=builder.create();dialog=d;d.setOnDismissListener(ignored->{cleanup.run();if(dialog==d){dialog=null;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);root.requestFocus();if(!stopped){trailer.resume();prefill();}}});d.show();return d;
    }
    private void toast(String value){Toast.makeText(this,value,Toast.LENGTH_SHORT).show();}
    private void menu(){
        if(prefs==null)return;cancelJob();
        if(current==null)setStatus("OK poursuit la recherche après fermeture du menu.");
        String[] labels={"Rechercher un film","Films indécis de cette session","J’aime ce film","Ajouter des films aimés","Mes plateformes","Mes critères","Pays du catalogue","Historique et films aimés","Annuler le dernier classement","Accès au catalogue et crédits","Sauvegarde et restauration","Changer de profil","Code PIN du profil"};
        show(new AlertDialog.Builder(this).setTitle("Vos envies de cinéma").setItems(labels,(d,which)->{
            switch(which){
                case 0:searchMovie();break;
                case 1:showUndecided();break;
                case 2:if(current!=null)like(current);else toast("Affichez d’abord un film");break;
                case 3:searchLiked();break;
                case 4:providers();break;
                case 5:criteria();break;
                case 6:regions();break;
                case 7:history();break;
                case 8:
                    final boolean[] undone={false};
                    if(changeHistory(()->undone[0]=prefs.history.undo())){if(undone[0])restart();else toast("Aucun classement à annuler");}break;
                case 9:access();break;
                case 10:backups();break;
                case 11:profilePicker(false);break;
                case 12:
                    Profiles.Profile target=profile;
                    if(profiles.hasPin(target))askProfilePin(target,()->profilePinSettings(target));
                    else profilePinSettings(target);
                    break;
                default:break;
            }
        }).setNegativeButton("Retour au film",null));
    }
    private LinearLayout form(){LinearLayout layout=new LinearLayout(this);layout.setOrientation(LinearLayout.VERTICAL);layout.setPadding(dp(24),dp(5),dp(24),dp(4));return layout;}
    private EditText field(LinearLayout form,String label,String value,int type){
        form.addView(text(label,15,MUTED));EditText input=new EditText(this);input.setText(value);input.setTextSize(18);input.setSingleLine();input.setInputType(type);form.addView(input,new LinearLayout.LayoutParams(-1,dp(48)));return input;
    }
    private void backups(){
        android.content.ComponentName picker=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").resolveActivity(getPackageManager());
        boolean files=picker!=null && !picker.getPackageName().contains("frameworkpackagestubs");
        show(new AlertDialog.Builder(this).setTitle("Sauvegarde et restauration")
            .setItems(files?new String[]{"Google Drive","Exporter un fichier","Importer un fichier"}:new String[]{"Google Drive"},(d,which)->{
                if(which==0)googleMenu();else chooseBackup(which==2);
            }).setNegativeButton("Retour",null));
    }
    private void googleMenu(){
        boolean connected=googleSession.connected();
        show(new AlertDialog.Builder(this).setTitle(connected?"Google Drive — connecté":"Google Drive")
            .setItems(connected?new String[]{"Sauvegarder sur Drive","Restaurer depuis Drive","Se déconnecter"}:new String[]{"Se connecter à Google"},(d,which)->{
                if(!connected)connectGoogle(false);
                else if(which==0)saveDrive();else if(which==1)listDrive();
                else try{googleSession.clear();googleMenu();}catch(IOException e){toast(e.getMessage());}
            }).setNegativeButton("Retour",null));
    }
    private void connectGoogle(boolean restore){
        GoogleDrive account=drive;
        run("Connexion à Google…",api->account.start(android.os.SystemClock.elapsedRealtime()),code->{
            restoreAfterGoogleLogin=restore;showGoogleCode(code);
        });
    }
    private void showGoogleCode(GoogleDrive.Code code){
        LinearLayout content=form();content.setOrientation(LinearLayout.HORIZONTAL);content.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout left=new LinearLayout(this);left.setOrientation(LinearLayout.VERTICAL);left.setGravity(Gravity.CENTER_HORIZONTAL);
        float height=getResources().getDisplayMetrics().heightPixels/getResources().getDisplayMetrics().density;
        int side=dp(Math.min(360,Math.max(120,height-210)));Bitmap image=null;
        try{image=qrCode(code.qrUrl(),side);}catch(IOException|WriterException ignored){}
        if(image!=null){
            ImageView qr=new ImageView(this);qr.setImageBitmap(image);qr.setScaleType(ImageView.ScaleType.CENTER);qr.setContentDescription("QR code de connexion Google");
            left.addView(qr,new LinearLayout.LayoutParams(side,side));
        }
        TextView userCode=text(code.userCode,28,WHITE);userCode.setTypeface(Typeface.MONOSPACE,Typeface.BOLD);userCode.setGravity(Gravity.CENTER);userCode.setPadding(0,dp(12),0,0);
        left.addView(userCode,new LinearLayout.LayoutParams(-1,-2));content.addView(left,new LinearLayout.LayoutParams(Math.max(side,dp(280)),-2));
        LinearLayout instructions=new LinearLayout(this);instructions.setOrientation(LinearLayout.VERTICAL);instructions.setPadding(dp(28),0,0,0);
        instructions.addView(text(image!=null?"Scannez avec votre téléphone":"Ouvrez sur votre téléphone :",22,WHITE));
        TextView url=text(code.url,18,GOLD);url.setTextIsSelectable(true);instructions.addView(url);
        content.addView(instructions,new LinearLayout.LayoutParams(0,-2,1));
        AlertDialog d=show(new AlertDialog.Builder(this).setTitle("Se connecter à Google").setView(content).setNegativeButton("Annuler",(dialog,which)->cancelGoogleLogin()));
        d.getWindow().setLayout(Math.min(dp(1000),getResources().getDisplayMetrics().widthPixels-dp(80)),WindowManager.LayoutParams.WRAP_CONTENT);
        googleLogin=d;d.setOnCancelListener(dialog->cancelGoogleLogin());
        googleHandler.postDelayed(()->pollGoogle(d,code),code.interval*1000L);
    }
    private Bitmap qrCode(String value,int size)throws WriterException{
        EnumMap<EncodeHintType,Object> hints=new EnumMap<>(EncodeHintType.class);hints.put(EncodeHintType.MARGIN,4);hints.put(EncodeHintType.ERROR_CORRECTION,ErrorCorrectionLevel.M);
        BitMatrix matrix=new QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,size,size,hints);int[] pixels=new int[size*size];
        for(int y=0;y<size;y++)for(int x=0;x<size;x++)pixels[y*size+x]=matrix.get(x,y)?Color.BLACK:Color.WHITE;
        return Bitmap.createBitmap(pixels,size,size,Bitmap.Config.RGB_565);
    }
    private void cancelGoogleLogin(){googleHandler.removeCallbacksAndMessages(null);googleLogin=null;restoreAfterGoogleLogin=false;cancelJob();}
    private void pollGoogle(AlertDialog login,GoogleDrive.Code code){
        if(stopped || dialog!=login || googleLogin!=login)return;
        GoogleDrive account=drive;GoogleSession session=googleSession;
        final IOException[] error={null};
        run("",api->{try{return account.poll(code,android.os.SystemClock.elapsedRealtime());}catch(IOException e){error[0]=e;return null;}},token->{
            if(dialog!=login || googleLogin!=login)return;
            if(error[0]!=null){
                googleLogin=null;login.dismiss();show(new AlertDialog.Builder(this).setTitle("Connexion Google interrompue").setMessage(error[0].getMessage()).setPositiveButton("Retour",(d,w)->googleMenu()));return;
            }
            if(token==null){googleHandler.postDelayed(()->pollGoogle(login,code),code.interval*1000L);return;}
            try{
                session.save(token);googleLogin=null;login.dismiss();
                boolean restore=restoreAfterGoogleLogin;restoreAfterGoogleLogin=false;
                if(restore)listDrive();else googleMenu();
            }
            catch(IOException e){googleLogin=null;login.dismiss();show(new AlertDialog.Builder(this).setTitle("Connexion non enregistrée").setMessage(e.getMessage()).setPositiveButton("Retour",null));}
        });
    }
    private interface DriveTask<T>{T run(GoogleDrive account,String access)throws Exception;}
    private <T> void runDrive(String message,DriveTask<T> task,Result<T> result){
        GoogleDrive account=drive;GoogleSession session=googleSession;
        run(message,api->{try{return task.run(account,account.access(session.read()));}catch(GoogleDrive.Reconnect e){session.clear();throw e;}},result);
    }
    private String backupName(){return "cinechoix-"+profile.name.replace('/','_').replace('\\','_')+"-"+java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss"))+".json";}
    private void saveDrive(){
        final String backup;
        try{backup=Backup.encodeDrive(prefs.filters(),prefs.history,prefs.token());}catch(IOException e){toast(e.getMessage());return;}
        String name=backupName();
        runDrive("Sauvegarde sur Google Drive…",(account,access)->account.save(access,backup,name),id->toast("Sauvegarde Google Drive enregistrée"));
    }
    private void listDrive(){
        runDrive("Chargement des sauvegardes…",(account,access)->account.list(access),files->{
            if(files.isEmpty()){show(new AlertDialog.Builder(this).setTitle("Google Drive").setMessage("Aucune sauvegarde CinéChoix sur ce compte.").setPositiveButton("Retour",(d,w)->googleMenu()));return;}
            String[] labels=new String[files.size()];
            for(int i=0;i<files.size();i++){
                GoogleDrive.Item file=files.get(i);labels[i]=file.name;
                try{labels[i]=java.time.OffsetDateTime.parse(file.date).atZoneSameInstant(java.time.ZoneId.systemDefault()).format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy 'à' HH:mm:ss"));}catch(java.time.DateTimeException ignored){}
            }
            show(new AlertDialog.Builder(this).setTitle("Restaurer — "+profile.name).setItems(labels,(d,index)->
                runDrive("Lecture de la sauvegarde…",(account,access)->account.load(access,files.get(index).id),this::confirmRestore)).setNegativeButton("Retour",null));
        });
    }
    private void chooseBackup(boolean restore){
        Intent intent=new Intent(restore?Intent.ACTION_OPEN_DOCUMENT:Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
        if(!restore)intent.putExtra(Intent.EXTRA_TITLE,backupName());
        pendingFileProfile=profile.id;
        try{startActivityForResult(intent,restore?OPEN_BACKUP:SAVE_BACKUP);}
        catch(android.content.ActivityNotFoundException e){pendingFileProfile=null;show(new AlertDialog.Builder(this).setTitle("Fichiers indisponibles")
            .setMessage("Aucun sélecteur de fichiers n’est installé sur cet appareil. Un sélecteur avec Google Drive ou un stockage local est nécessaire.")
            .setPositiveButton("OK",null));}
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request!=SAVE_BACKUP && request!=OPEN_BACKUP)return;
        String owner=pendingFileProfile;pendingFileProfile=null;
        if(result!=RESULT_OK || data==null || data.getData()==null)return;
        if(profile==null || !profile.id.equals(owner)){toast("Ce fichier concernait un autre profil. Réessayez depuis le profil actif.");return;}
        android.net.Uri uri=data.getData();
        int mode=request==OPEN_BACKUP?Intent.FLAG_GRANT_READ_URI_PERMISSION:Intent.FLAG_GRANT_WRITE_URI_PERMISSION;
        if(!android.content.ContentResolver.SCHEME_CONTENT.equals(uri.getScheme()) || (data.getFlags()&mode)==0
            || checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),mode)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
            setStatus("Accès au fichier de sauvegarde refusé.");return;
        }
        if(request==OPEN_BACKUP){
            run("Lecture de la sauvegarde…",api->{
                try(java.io.InputStream in=getContentResolver().openInputStream(uri)){return Backup.read(in);}
                catch(SecurityException e){throw new IOException("Accès au fichier de sauvegarde refusé.",e);}
            },this::confirmRestore);
        }else{
            final String json;
            try{json=Backup.encode(prefs.filters(),prefs.history);}catch(IOException e){setStatus(e.getMessage());return;}
            run("Sauvegarde en cours…",api->{
                try(java.io.OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException("Fichier inaccessible");
                    out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }catch(IOException|SecurityException e){throw new IOException("Sauvegarde impossible. Vérifiez le stockage choisi et réessayez.",e);}
                return true;
            },done->toast("Sauvegarde enregistrée"));
        }
    }
    private void confirmRestore(Backup backup){
        AlertDialog d=show(new AlertDialog.Builder(this).setTitle("Restaurer — "+profile.name+" ?")
            .setMessage(backup.filters.providers.size()+" plateformes · "+backup.history.entries.size()+" films\nLes plateformes, critères et l’historique du profil « "+profile.name+" » seront remplacés."
                +(backup.tmdbToken==null?"":" Le jeton TMDB de la sauvegarde sera également restauré."))
            .setPositiveButton("Restaurer",null).setNegativeButton("Annuler",null));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                prefs.restore(backup);
                if(backup.tmdbToken!=null){cancelJob();catalogue=new Catalogue(prefs.token());}
                d.dismiss();restart();toast("Sauvegarde restaurée");
            }
            catch(IOException e){toast(e.getMessage());}
        });
        Button restore=d.getButton(AlertDialog.BUTTON_POSITIVE);restore.post(restore::requestFocusFromTouch);
    }
    private void access(){
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        LinearLayout form=form();
        form.addView(text("Compte TMDB gratuit → Paramètres → API → Jeton d’accès en lecture à l’API. Utilisez le jeton long, pas la clé API courte. Aucun identifiant de streaming n’est demandé.",15,WHITE));
        EditText token=field(form,"Jeton de lecture TMDB",prefs.token(),InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_VARIATION_PASSWORD);
        TextView credits=text("Catalogue et images : TMDB. Disponibilités : JustWatch.\nCe produit utilise l’API TMDB mais n’est ni approuvé ni certifié par TMDB.\nBandes-annonces : NewPipeExtractor (GPLv3+) et lecteur Android, sans vos jetons ni sauvegardes Drive.\nCatalogues indicatifs ; VF et options de votre abonnement à vérifier.",13,MUTED);form.addView(credits);
        addCredits(form);
        AlertDialog d=show(new AlertDialog.Builder(this).setTitle("Accès gratuit au catalogue").setView(form).setPositiveButton("Enregistrer",null).setNegativeButton("Retour",null));
        d.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String value=token.getText().toString().trim().replaceFirst("(?i)^Bearer +","");
            if(!value.isEmpty() && !value.matches("[A-Za-z0-9._-]+")){token.setError("Le jeton contient des caractères invalides");return;}
            try{
                prefs.token(value);cancelJob();catalogue=new Catalogue(value);d.dismiss();restart();
                if(!value.isEmpty() && googleSession.connected())saveDrive();
            }catch(IOException e){token.setError(e.getMessage());}
        });
    }
    private void addCredits(LinearLayout layout){
        LinearLayout logos=new LinearLayout(this);logos.setGravity(Gravity.CENTER_VERTICAL);
        ImageView tmdb=new ImageView(this);tmdb.setImageResource(R.drawable.tmdb);tmdb.setContentDescription("The Movie Database");tmdb.setScaleType(ImageView.ScaleType.FIT_CENTER);logos.addView(tmdb,new LinearLayout.LayoutParams(dp(100),dp(26)));
        ImageView jw=new ImageView(this);jw.setImageResource(R.drawable.justwatch);jw.setContentDescription("JustWatch");jw.setScaleType(ImageView.ScaleType.FIT_CENTER);LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(100),dp(26));lp.leftMargin=dp(20);logos.addView(jw,lp);layout.addView(logos);
    }
    private CharSequence platformLabel(Movie.Provider provider){
        if(!Platform.isFree(provider.id))return provider.name;
        android.text.SpannableString label=new android.text.SpannableString(provider.name+"   Gratuit");
        android.graphics.drawable.Drawable gift=getDrawable(R.drawable.free_gift);
        gift.setBounds(0,0,dp(26),dp(26));
        label.setSpan(new android.text.style.ImageSpan(gift,android.text.style.ImageSpan.ALIGN_BASELINE),provider.name.length()+3,label.length(),android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return label;
    }
    private void providers(){
        if(prefs.token().isEmpty()){access();return;}
        Movie.Filters f=prefs.filters();
        run("Chargement des plateformes…",api->api.providers(f.region),list->showProviders(list,f));
    }
    private void showProviders(List<Movie.Provider> providers,Movie.Filters f){
        List<Movie.Provider> list=new ArrayList<>(providers);
        java.text.Collator alphabet=java.text.Collator.getInstance(Locale.FRENCH);
        list.sort((a,b)->alphabet.compare(a.name,b.name));
        CharSequence[] names=new CharSequence[list.size()];boolean[] selected=new boolean[list.size()];
        for(int i=0;i<list.size();i++){
            names[i]=platformLabel(list.get(i));
            for(int id:f.providers)if(Platform.service(id)==Platform.service(list.get(i).id))selected[i]=true;
        }
        LinearLayout shortcuts=new LinearLayout(this);
        LinearLayout heading=new LinearLayout(this);heading.setOrientation(LinearLayout.VERTICAL);heading.setPadding(dp(24),dp(16),dp(24),dp(8));
        heading.addView(text("Vos plateformes — "+f.region,22,WHITE));heading.addView(shortcuts);
        Button all=new Button(this);all.setText("Tout cocher");
        Button free=new Button(this);free.setText("Cocher les gratuites");
        shortcuts.addView(all,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        shortcuts.addView(free,new LinearLayout.LayoutParams(0,ViewGroup.LayoutParams.WRAP_CONTENT,1));
        AlertDialog d=show(new AlertDialog.Builder(this).setCustomTitle(heading)
            .setMultiChoiceItems(names,selected,(dialog,index,on)->selected[index]=on).setPositiveButton("Enregistrer",(dialog,w)->{
                Set<Integer> keep=Platform.selection(f.providers,list,selected);f.providers.clear();f.providers.addAll(keep);
                saveFilters(f);
            }).setNegativeButton("Retour",null));
        for(int i=0;i<selected.length;i++)d.getListView().setItemChecked(i,selected[i]);
        View.OnClickListener check=v->{
            for(int i=0;i<list.size();i++)if(v==all || Platform.isFree(list.get(i).id)){
                selected[i]=true;d.getListView().setItemChecked(i,true);
            }
            d.getButton(AlertDialog.BUTTON_POSITIVE).requestFocus();
        };
        all.setOnClickListener(check);free.setOnClickListener(check);
    }
    private void saveFilters(Movie.Filters f){try{prefs.filters(f);restart();}catch(IOException e){setStatus(e.getMessage());}}
    private void criteria(){
        show(new AlertDialog.Builder(this).setTitle("Critères de sélection").setItems(new String[]{"Durée et années","Genres"},(d,w)->{if(w==0)bounds();else genres();}).setNegativeButton("Retour",null));
    }
    private void bounds(){
        Movie.Filters f=prefs.filters();LinearLayout form=form();form.addView(text("Laissez vide pour ne pas limiter.",15,WHITE));
        EditText runtime=field(form,"Durée maximale en minutes",f.maxRuntime==0?"":String.valueOf(f.maxRuntime),InputType.TYPE_CLASS_NUMBER);
        EditText min=field(form,"Année de début",f.minYear==0?"":String.valueOf(f.minYear),InputType.TYPE_CLASS_NUMBER);
        EditText max=field(form,"Année de fin",f.maxYear==0?"":String.valueOf(f.maxYear),InputType.TYPE_CLASS_NUMBER);
        AlertDialog d=show(new AlertDialog.Builder(this).setTitle("Durée et années").setView(form).setPositiveButton("Enregistrer",null).setNegativeButton("Retour",null));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            try{
                int r=number(runtime,1,1440),a=number(min,1870,2100),b=number(max,1870,2100);
                if(a>0 && b>0 && a>b){max.setError("La fin doit être après le début");return;}
                f.maxRuntime=r;f.minYear=a;f.maxYear=b;d.dismiss();saveFilters(f);
            }catch(IllegalArgumentException ignored){ }
        });
    }
    private int number(EditText input,int min,int max){
        String s=input.getText().toString().trim();if(s.isEmpty())return 0;
        try{int n=Integer.parseInt(s);if(n>=min && n<=max)return n;}catch(NumberFormatException ignored){ }
        input.setError("Valeur entre "+min+" et "+max);throw new IllegalArgumentException();
    }
    private void genres(){
        if(prefs.token().isEmpty()){access();return;}
        run("Chargement des genres…",Catalogue::genres,map->{
            List<Integer> ids=new ArrayList<>(map.keySet());Movie.Filters f=prefs.filters();boolean[] selected=new boolean[ids.size()];String[] labels=new String[ids.size()];
            for(int i=0;i<ids.size();i++){labels[i]=map.get(ids.get(i));selected[i]=f.genres.contains(ids.get(i));}
            show(new AlertDialog.Builder(this).setTitle("Genres — au moins un parmi les choix").setMultiChoiceItems(labels,selected,(d,i,on)->selected[i]=on).setPositiveButton("Enregistrer",(d,w)->{
                f.genres.clear();for(int i=0;i<ids.size();i++)if(selected[i])f.genres.add(ids.get(i));saveFilters(f);
            }).setNegativeButton("Retour",null));
        });
    }
    private void regions(){
        if(prefs.token().isEmpty()){access();return;}
        run("Chargement des pays…",Catalogue::regions,map->{
            List<String> ids=new ArrayList<>(map.keySet());String[] labels=map.values().toArray(new String[0]);
            show(new AlertDialog.Builder(this).setTitle("Pays du catalogue").setItems(labels,(d,i)->{
                Movie.Filters f=prefs.filters();if(!f.region.equals(ids.get(i))){f.region=ids.get(i);f.providers.clear();saveFilters(f);toast("Choisissez vos plateformes pour ce pays");}
            }).setNegativeButton("Retour",null));
        });
    }
    private void searchMovie(){
        if(prefs.token().isEmpty()){access();return;}
        LinearLayout form=form();EditText query=field(form,"Titre du film","",InputType.TYPE_CLASS_TEXT);
        AlertDialog d=show(new AlertDialog.Builder(this).setTitle("Rechercher un film").setView(form).setPositiveButton("Rechercher",null).setNegativeButton("Retour",null));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String q=query.getText().toString().trim();if(q.isEmpty()){query.setError("Saisissez un titre");return;}d.dismiss();
            run("Recherche de films…",api->api.search(q),movies->{
                if(movies.isEmpty()){toast("Aucun film trouvé");return;}
                showSearchResults(q,movies);
            });
        });
    }
    private void showSearchResults(String query,List<Movie> movies){
        LinearLayout page=new LinearLayout(this);page.setOrientation(LinearLayout.VERTICAL);page.setPadding(dp(24),dp(18),dp(24),dp(18));page.setBackgroundColor(BG);
        LinearLayout heading=new LinearLayout(this);heading.setGravity(Gravity.CENTER_VERTICAL);page.addView(heading,new LinearLayout.LayoutParams(-1,-2));
        TextView label=text("Résultats pour « "+query+" »",24,WHITE);label.setTypeface(null,Typeface.BOLD);heading.addView(label,new LinearLayout.LayoutParams(0,-2,1));
        TextView back=text("←  Retour",15,MUTED);back.setGravity(Gravity.CENTER);back.setPadding(dp(16),dp(8),dp(16),dp(8));back.setBackground(surface(PANEL,18));heading.addView(back,new LinearLayout.LayoutParams(-2,dp(38)));
        TextView count=text(movies.size()+" film"+(movies.size()>1?"s":""),13,MUTED);count.setPadding(0,dp(3),0,dp(12));page.addView(count);
        GridView grid=new GridView(this);grid.setNumColumns(phoneLayout()?5:6);grid.setHorizontalSpacing(dp(10));grid.setVerticalSpacing(dp(12));grid.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);grid.setGravity(Gravity.CENTER);grid.setSelector(surface(0x55efcb85,12));grid.setDrawSelectorOnTop(true);page.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
        SearchGridAdapter adapter=new SearchGridAdapter(movies);grid.setAdapter(adapter);
        AlertDialog d=show(new AlertDialog.Builder(this).setView(page),adapter::close);android.view.Window window=d.getWindow();if(window!=null){window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));window.setLayout(-1,-1);}
        back.setOnClickListener(v->d.dismiss());grid.setOnItemClickListener((parent,view,position,id)->{int movieId=movies.get(position).id;d.dismiss();run("Chargement du film…",api->api.details(movieId,prefs.filters()),this::display);});grid.setSelection(0);grid.requestFocus();
    }
    private final class SearchGridAdapter extends BaseAdapter{
        private final List<Movie> movies;private final Catalogue images=new Catalogue(prefs.token());private final ExecutorService loader=Executors.newFixedThreadPool(3);private final Map<String,Bitmap> bitmaps=new HashMap<>();private final Set<String> loading=new HashSet<>(),failed=new HashSet<>();private boolean closed;
        SearchGridAdapter(List<Movie> movies){this.movies=movies;}
        @Override public int getCount(){return movies.size();}
        @Override public Movie getItem(int position){return movies.get(position);}
        @Override public long getItemId(int position){return movies.get(position).id;}
        @Override public View getView(int position,View recycled,android.view.ViewGroup parent){
            LinearLayout card;ImageView cover;TextView caption;
            if(recycled instanceof LinearLayout && recycled.getTag() instanceof Object[]){card=(LinearLayout)recycled;Object[] holder=(Object[])card.getTag();cover=(ImageView)holder[0];caption=(TextView)holder[1];}
            else{card=new LinearLayout(MainActivity.this);card.setOrientation(LinearLayout.VERTICAL);card.setGravity(Gravity.CENTER);card.setPadding(dp(5),dp(5),dp(5),dp(5));card.setFocusable(false);card.setBackground(surface(PANEL,12));cover=new ImageView(MainActivity.this);cover.setScaleType(ImageView.ScaleType.CENTER_CROP);cover.setClipToOutline(true);cover.setBackground(surface(0xff263349,10));card.addView(cover,new LinearLayout.LayoutParams(-1,dp(phoneLayout()?170:190)));caption=text("",phoneLayout()?11:13,WHITE);caption.setGravity(Gravity.CENTER);caption.setMaxLines(2);caption.setEllipsize(android.text.TextUtils.TruncateAt.END);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,dp(phoneLayout()?36:42));cp.topMargin=dp(5);card.addView(caption,cp);card.setTag(new Object[]{cover,caption});}
            Movie movie=getItem(position);String year=movie.release.length()>=4?movie.release.substring(0,4):"";caption.setText(movie.title+(year.isEmpty()?"":"\n"+year));card.setContentDescription(movie.title+(year.isEmpty()?"":" ("+year+")"));cover.setTag(movie.poster);
            Bitmap bitmap; synchronized(this){bitmap=bitmaps.get(movie.poster);}if(bitmap!=null)cover.setImageBitmap(bitmap);else{cover.setImageResource(fr.cinechoix.R.drawable.cinechoix_logo);load(movie.poster);}
            return card;
        }
        private synchronized void load(String path){
            if(closed || path.isEmpty() || failed.contains(path) || bitmaps.containsKey(path) || !loading.add(path))return;
            loader.submit(()->{Bitmap bitmap=null;try{bitmap=decodeImage(images.poster(path),512,768);}catch(IOException ignored){}Bitmap found=bitmap;root.post(()->{synchronized(SearchGridAdapter.this){loading.remove(path);if(closed){if(found!=null)found.recycle();return;}if(found!=null)bitmaps.put(path,found);else failed.add(path);}notifyDataSetChanged();});});
        }
        synchronized void close(){closed=true;images.cancel();loader.shutdownNow();for(Bitmap bitmap:bitmaps.values())bitmap.recycle();bitmaps.clear();loading.clear();failed.clear();}
    }
    private void searchLiked(){
        if(prefs.token().isEmpty()){access();return;}
        LinearLayout form=form();EditText query=field(form,"Titre d’un film aimé","",InputType.TYPE_CLASS_TEXT);
        AlertDialog d=show(new AlertDialog.Builder(this).setTitle("Vos films aimés").setView(form).setPositiveButton("Rechercher",null).setNegativeButton("Retour",null));
        d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String q=query.getText().toString().trim();if(q.isEmpty()){query.setError("Saisissez un titre");return;}d.dismiss();
            run("Recherche de films…",api->api.search(q),movies->{
                if(movies.isEmpty()){toast("Aucun film trouvé");return;}
                String[] names=new String[movies.size()];for(int i=0;i<names.length;i++){Movie m=movies.get(i);names[i]=m.title+(m.release.length()>=4?" ("+m.release.substring(0,4)+")":"");}
                show(new AlertDialog.Builder(this).setTitle("Ajouter un film aimé").setItems(names,(s,i)->like(movies.get(i))).setNegativeButton("Retour",null));
            });
        });
    }
    private void history(){
        List<History.Entry> entries=new ArrayList<>(prefs.history.entries.values());Collections.reverse(entries);
        if(entries.isEmpty()){toast("Votre historique est encore vide");return;}
        String[] names=new String[entries.size()];
        for(int i=0;i<entries.size();i++){History.Entry e=entries.get(i);names[i]=e.title+" — "+(e.status.equals("seen")?"Déjà vu":e.status.equals("rejected")?"Pas intéressé":"")+(e.liked?" ♥ Aimé":e.disliked?" · Pas aimé":"");}
        show(new AlertDialog.Builder(this).setTitle("Historique et films aimés").setItems(names,(d,i)->{
            History.Entry entry=entries.get(i);
            show(new AlertDialog.Builder(this).setTitle(entry.title).setItems(new String[]{"J’aime ce film","Retirer de l’historique et des favoris"},(s,w)->{
                if(changeHistory(()->{if(w==0)prefs.history.like(entry.id,entry.title);else prefs.history.remove(entry.id);})){shown.remove(entry.id);resetEngine();prefill();toast("Historique mis à jour");}
            }).setNegativeButton("Retour",null));
        }).setNegativeButton("Retour",null));
    }
    private void watch(){
        if(busy)return;if(current==null){next();return;}
        if(!watchAvailable)return;
        List<Movie.Provider> choices=new ArrayList<>();Set<Platform.Service> services=EnumSet.noneOf(Platform.Service.class);
        Set<Platform.Service> selectedServices=selectedServices();for(Movie.Provider p:current.providers)if(selectedServices.contains(Platform.service(p.id))){
            Platform.Service service=Platform.service(p.id);if(service!=null && services.add(service))choices.add(p);
        }
        if(choices.size()==1)launch(choices.get(0));
        else{String[] names=new String[choices.size()];for(int i=0;i<names.length;i++)names[i]=Platform.service(choices.get(i).id).label;
            show(new AlertDialog.Builder(this).setTitle("Regarder « "+current.title+" »").setItems(names,(d,i)->launch(choices.get(i))).setNegativeButton("Retour",null));}
    }
    private void launch(Movie.Provider provider){
        List<ResolveInfo> installed=launchableApps();List<ResolveInfo> matches=new ArrayList<>();
        for(ResolveInfo app:installed){String p=app.activityInfo.packageName;
            if(Platform.matches(provider.name,p))matches.add(app);
        }
        Platform.Service service=Platform.service(provider.id);
        if(matches.isEmpty() && service!=null && !service.androidPackage.isEmpty()){offerAppInstall(provider);return;}
        if(matches.isEmpty() && (provider.id==Insomnia.PROVIDER || provider.id==CineOcs.PROVIDER)){open(null,provider);return;}
        if(matches.isEmpty()){
            show(new AlertDialog.Builder(this).setTitle(provider.name+" n’est pas détectée").setMessage("Recherchez « "+current.title+" » dans votre application de streaming. Vous pouvez choisir l’application TV correspondante si elle porte un autre nom.").setPositiveButton("Choisir une application",(d,w)->chooseApp(installed,provider)).setNegativeButton("Retour au film",null));return;
        }
        if(matches.size()==1)open(matches.get(0),provider);
        else{String[] names=new String[matches.size()];for(int i=0;i<names.length;i++)names[i]=matches.get(i).loadLabel(getPackageManager()).toString();
            show(new AlertDialog.Builder(this).setTitle("Choisir l’application").setItems(names,(d,i)->open(matches.get(i),provider)).setNegativeButton("Retour",null));}
    }
    private List<ResolveInfo> launchableApps(){
        Map<String,ResolveInfo> apps=new LinkedHashMap<>();
        for(String category:new String[]{Intent.CATEGORY_LEANBACK_LAUNCHER,Intent.CATEGORY_LAUNCHER}){
            Intent query=new Intent(Intent.ACTION_MAIN).addCategory(category);
            for(ResolveInfo app:getPackageManager().queryIntentActivities(query,0))apps.putIfAbsent(app.activityInfo.packageName,app);
        }
        return new ArrayList<>(apps.values());
    }
    private void open(ResolveInfo app,Movie.Provider provider){
        Movie movie=current;if(movie==null)return;
        String packageName=app==null?"":app.activityInfo.packageName,region=prefs.filters().region;
        run("Recherche du lien du film…",api->{
            try{return api.streamLink(movie,provider.name,packageName,region);}catch(IOException e){return "";}
        },link->{
            if(current!=movie)return;
            if(!link.isEmpty()){
                try{
                    Intent intent=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(link));
                    if(!packageName.isEmpty())intent.setPackage(packageName);
                    android.content.ComponentName handler=intent.resolveActivity(getPackageManager());
                    if(handler!=null && handler.getPackageName().equals("com.google.android.tv.frameworkpackagestubs"))throw new android.content.ActivityNotFoundException();
                    if(packageName.equals("com.netflix.ninja"))intent.putExtra("source","30");
                    startActivity(intent);
                    setStatus("");return;
                }catch(android.content.ActivityNotFoundException | SecurityException e){/* Repli explicite ci-dessous. */}
            }
            setStatus("Lien direct indisponible pour ce film.");
            if(app==null){
                Platform.Service service=Platform.service(provider.id);
                if(service!=null && !service.androidPackage.isEmpty() && !link.isEmpty())offerAppInstall(provider);
                else toast("Installez une application compatible ou un navigateur TV pour ouvrir ce film.");
                return;
            }
            show(new AlertDialog.Builder(this).setTitle("Lien du film indisponible")
                .setMessage("Recherchez « "+movie.title+" » dans "+provider.name+". L’ouverture de l’application seule reste possible.")
                .setPositiveButton("Ouvrir l’application",(d,w)->openApp(app)).setNegativeButton("Retour au film",null));
        });
    }
    private void offerAppInstall(Movie.Provider provider){
        Platform.Service service=Platform.service(provider.id);
        if(service==null || service.androidPackage.isEmpty())return;
        setStatus("");
        AlertDialog.Builder builder=new AlertDialog.Builder(this).setTitle("Installer "+service.label)
            .setMessage("Installez "+service.label+" pour ouvrir ce film.")
            .setPositiveButton("Ouvrir le Play Store",(d,w)->{
                try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("market://details?id="+service.androidPackage)).setPackage("com.android.vending"));}
                catch(android.content.ActivityNotFoundException | SecurityException e){toast("Recherchez "+service.label+" dans le magasin d’applications de votre TV.");}
            }).setNegativeButton("Retour au film",null);
        builder.setNeutralButton("Site web",(d,w)->open(null,provider));
        show(builder);
    }
    private void openApp(ResolveInfo app){
        String name=app.activityInfo.packageName;
        Intent intent=getPackageManager().getLeanbackLaunchIntentForPackage(name);
        if(intent==null)intent=getPackageManager().getLaunchIntentForPackage(name);
        if(intent==null){toast("Impossible d’ouvrir cette application");return;}
        try{startActivity(intent);}
        catch(android.content.ActivityNotFoundException | SecurityException e){toast("Impossible d’ouvrir cette application");}
    }
    private void chooseApp(List<ResolveInfo> apps,Movie.Provider provider){
        List<ResolveInfo> choices=new ArrayList<>();for(ResolveInfo app:apps)if(!app.activityInfo.packageName.equals(getPackageName()))choices.add(app);
        choices.sort(Comparator.comparing(app->app.loadLabel(getPackageManager()).toString()));
        String[] names=new String[choices.size()];for(int i=0;i<names.length;i++)names[i]=choices.get(i).loadLabel(getPackageManager()).toString();
        show(new AlertDialog.Builder(this).setTitle("Application pour regarder le film").setItems(names,(d,i)->open(choices.get(i),provider)).setNegativeButton("Retour",null));
    }
    @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(!focus)keys.reset();}
    @Override protected void onSaveInstanceState(Bundle saved){
        saved.putBoolean("profileChosen",profileChosen && !chooserVisible);if(profile!=null)saved.putString("profileId",profile.id);
        saved.putString("pendingFileProfile",pendingFileProfile);
        if(current!=null){
            Movie m=current;Bundle b=new Bundle();b.putInt("id",m.id);b.putString("title",m.title);b.putString("release",m.release);b.putString("overview",m.overview);b.putString("poster",m.poster);b.putString("reason",m.reason);b.putInt("runtime",m.runtime);
            b.putString("directors",m.directors);b.putString("backdrop",m.backdrop);b.putString("sharedBy",m.sharedBy);
            b.putDouble("rating",m.rating);b.putInt("votes",m.votes);
            b.putString("trailer",m.trailer);b.putInt("trailerLanguage",m.trailerLanguage);b.putBoolean("youtubeSearched",m.youtubeSearched);
            b.putIntegerArrayList("genres",new ArrayList<>(m.genres));b.putStringArrayList("genreLabels",new ArrayList<>(m.genreLabels));
            ArrayList<Integer> ids=new ArrayList<>();ArrayList<String> names=new ArrayList<>();for(Movie.Provider p:m.providers){ids.add(p.id);names.add(p.name);}
            ArrayList<String> actorNames=new ArrayList<>(),actorPhotos=new ArrayList<>();for(Movie.Actor actor:m.cast){actorNames.add(actor.name);actorPhotos.add(actor.photo);}
            b.putIntegerArrayList("providerIds",ids);b.putStringArrayList("providerNames",names);b.putStringArrayList("actorNames",actorNames);b.putStringArrayList("actorPhotos",actorPhotos);saved.putBundle("movie",b);
        }
        super.onSaveInstanceState(saved);
    }
    private boolean restoreMovie(Bundle b){
        if(b==null || b.getInt("id")<=0)return false;
        Movie m=new Movie(b.getInt("id"),b.getString("title","Film"));m.release=b.getString("release","");m.overview=b.getString("overview","");m.poster=b.getString("poster","");m.reason=b.getString("reason","Selon vos critères");m.runtime=b.getInt("runtime");
        m.directors=b.getString("directors","");m.backdrop=b.getString("backdrop","");m.sharedBy=b.getString("sharedBy");
        m.rating=b.getDouble("rating");m.votes=b.getInt("votes");
        m.trailer=b.getString("trailer","");m.trailerLanguage=b.getInt("trailerLanguage");m.youtubeSearched=b.getBoolean("youtubeSearched");
        ArrayList<Integer> genres=b.getIntegerArrayList("genres"),ids=b.getIntegerArrayList("providerIds");ArrayList<String> names=b.getStringArrayList("providerNames"),labels=b.getStringArrayList("genreLabels"),actorNames=b.getStringArrayList("actorNames"),actorPhotos=b.getStringArrayList("actorPhotos");
        if(genres!=null)m.genres.addAll(genres);if(labels!=null)m.genreLabels.addAll(labels);
        if(ids!=null && names!=null)for(int i=0;i<Math.min(ids.size(),names.size());i++)m.providers.add(new Movie.Provider(ids.get(i),names.get(i)));
        if(actorNames!=null && actorPhotos!=null)for(int i=0;i<Math.min(4,Math.min(actorNames.size(),actorPhotos.size()));i++)m.cast.add(new Movie.Actor(actorNames.get(i),actorPhotos.get(i)));
        if(!m.matches(prefs.filters(),LocalDate.now().toString()) || prefs.history.excluded().contains(m.id))return false;
        display(m);return true;
    }
    @Override protected void onStop(){super.onStop();stopped=true;cancelSummaryScroll();if(googleLogin!=null){googleLogin.dismiss();googleLogin=null;}googleHandler.removeCallbacksAndMessages(null);cancelJob();trailer.keepPreloaded(Collections.emptyList(),null);keys.reset();}
    @Override protected void onPause(){trailer.pause();super.onPause();}
    @Override protected void onResume(){super.onResume();stopped=false;root.requestFocus();if(dialog==null){trailer.resume();if(current!=null && root.getVisibility()==View.VISIBLE)showSummary(current.overview.isEmpty()?"Résumé français non disponible.":current.overview);prefill();}}
    @Override protected void onDestroy(){cancelSummaryScroll();cancelJob();suggestions=null;stopRefill();refillWorker.shutdownNow();worker.shutdownNow();trailer.close();releasePoster();super.onDestroy();}
}
