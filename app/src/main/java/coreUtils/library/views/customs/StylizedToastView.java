package coreUtils.library.views.customs;

import static android.content.res.ColorStateList.valueOf;

import android.content.Context;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.ColorInt;
import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.view.ContextThemeWrapper;

import com.nextgen.R;

import coreUtils.base.BaseActivity;
import coreUtils.library.networks.URLUtility;
import coreUtils.library.strings.StringHelper;

@SuppressWarnings("ALL")
public class StylizedToastView extends Toast {

  private final View rootView;
  private final TextView textView;
  private final ImageView imageView;

  public StylizedToastView(@NonNull Context context, @NonNull View view) {
    super(context);
    this.rootView = view;
    this.textView = view.findViewById(R.id.txLabel);
    this.imageView = view.findViewById(R.id.imgIcon);
    setView(view);
  }

  public static StylizedToastView create(@NonNull BaseActivity<?> activity,
                                         @Nullable CharSequence message) {

    if (message == null) return null;
    String msg = message.toString().trim();

    if (msg.isEmpty()) return null;
    if (URLUtility.isValidURL(msg)) return null;

    ContextThemeWrapper themedContext =
        new ContextThemeWrapper(activity, R.style.style_application);

    LayoutInflater inflater = LayoutInflater.from(themedContext);
    View view = inflater.inflate(R.layout.layout_stylized_toast_1, null, false);

    Context applicationContext = activity.getApplicationContext();
    StylizedToastView toast = new StylizedToastView(applicationContext, view);
    toast.setMessage(message);
    toast.setDuration(LENGTH_LONG);

    return toast;
  }

  public static void show(@NonNull BaseActivity<?> activity,
                          @NonNull CharSequence message) {
    StylizedToastView toast = create(activity, message);
    if (toast != null) {
      toast.show();
    }
  }

  public static void showSuccess(@NonNull BaseActivity<?> activity,
                                 @NonNull CharSequence message) {
    StylizedToastView toast = create(activity, message);
    if (toast == null) return;

    toast.setIcon(R.drawable.ic_okay_check)
        .setIconTint(activity.getColor(R.color.style_color_success))
        .setTextColor(activity.getColor(R.color.style_color_success_text))
        .show();
  }

  public static void showError(@NonNull BaseActivity<?> activity,
                               @NonNull CharSequence message) {
    StylizedToastView toast = create(activity, message);
    if (toast == null) return;

    toast.setIcon(R.drawable.ic_close_cross)
        .setIconTint(activity.getColor(R.color.style_color_error))
        .setTextColor(activity.getColor(R.color.style_color_error_text))
        .show();
  }

  public static void showWarning(@NonNull BaseActivity<?> activity,
                                 @NonNull CharSequence message) {
    StylizedToastView toast = create(activity, message);
    if (toast == null) return;
    toast.setIcon(R.drawable.ic_information)
        .setIconTint(activity.getColor(R.color.style_color_warning))
        .setTextColor(activity.getColor(R.color.style_color_warning_text))
        .show();
  }

  public static void showCustom(@NonNull BaseActivity<?> activity,
                                @NonNull CharSequence message,
                                @DrawableRes int icon,
                                @ColorInt int iconTint,
                                @ColorInt int textColor) {
    StylizedToastView toast = create(activity, message);
    if (toast == null) return;

    toast.setIcon(icon)
        .setIconTint(activity.getColor(iconTint))
        .setTextColor(activity.getColor(textColor))
        .show();
  }

  public StylizedToastView setIcon(@DrawableRes int iconResId) {
    if (imageView != null) {
      imageView.setVisibility(View.VISIBLE);
      imageView.setImageResource(iconResId);
    }
    return this;
  }

  public StylizedToastView setIcon(@Nullable Drawable drawable) {
    if (imageView != null) {
      imageView.setVisibility(View.VISIBLE);
      imageView.setImageDrawable(drawable);
    }
    return this;
  }

  public StylizedToastView hideIcon() {
    if (imageView != null) {
      imageView.setVisibility(View.GONE);
    }
    return this;
  }

  public StylizedToastView setIconTint(@ColorInt int color) {
    if (imageView != null) {
      imageView.setImageTintList(valueOf(color));
      imageView.setColorFilter(color, PorterDuff.Mode.SRC_IN);
    }
    return this;
  }

  public StylizedToastView setMessage(CharSequence message) {
    if (textView != null) {
      textView.setText(message == null ? null :
          StringHelper.span(textView, message));
    }
    return this;
  }

  @Override
  public void setText(int resId) {
    setMessage(rootView.getContext().getText(resId));
  }

  @Override
  public void setText(CharSequence charSequence) {
    setMessage(charSequence);
  }

  public StylizedToastView setTextColor(@ColorInt int color) {
    if (textView != null) {
      textView.setTextColor(color);
    }
    return this;
  }

  public StylizedToastView setTextSize(float sizeSp) {
    if (textView != null) {
      textView.setTextSize(sizeSp);
    }
    return this;
  }

  public StylizedToastView setTypeface(Typeface typeface) {
    if (textView != null) {
      textView.setTypeface(typeface);
    }
    return this;
  }

  public StylizedToastView setToastGravity(int gravity,
                                           int xOffset, int yOffset) {
    setGravity(gravity, xOffset, yOffset);
    return this;
  }

  public StylizedToastView setToastDuration(int duration) {
    setDuration(duration);
    return this;
  }

  public void showToast() {
    show();
  }
}
