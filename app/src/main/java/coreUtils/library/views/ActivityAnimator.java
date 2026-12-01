package coreUtils.library.views;

import android.app.Activity;
import android.os.Build;

import androidx.annotation.Nullable;
import androidx.core.app.ActivityOptionsCompat;

import com.tubeaio.R;

import coreUtils.base.BaseActivity;

@SuppressWarnings("deprecation")
public final class ActivityAnimator {
  
  private ActivityAnimator() {}
  
  public static void animActivityFade(@Nullable BaseActivity<?> activity) {
    if (activity != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        activity.overrideActivityTransition(
          Activity.OVERRIDE_TRANSITION_OPEN,
          R.anim.anim_fade_enter,
          R.anim.anim_fade_exit
        );
      } else {
        activity.overridePendingTransition(
          R.anim.anim_fade_enter,
          R.anim.anim_fade_exit
        );
      }
    }
  }
  
  public static void animActivityInAndOut(@Nullable BaseActivity<?> activity) {
    if (activity != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        activity.overrideActivityTransition(
          Activity.OVERRIDE_TRANSITION_OPEN,
          R.anim.anim_in_out_enter,
          R.anim.anim_in_out_exit
        );
      } else {
        activity.overridePendingTransition(
          R.anim.anim_in_out_enter,
          R.anim.anim_in_out_exit
        );
      }
    }
  }
  
  public static void animActivitySlideDown(@Nullable BaseActivity<?> activity) {
    if (activity != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        activity.overrideActivityTransition(
          Activity.OVERRIDE_TRANSITION_OPEN,
          R.anim.anim_slide_down_enter,
          R.anim.anim_slide_down_exit
        );
      } else {
        activity.overridePendingTransition(
          R.anim.anim_slide_down_enter,
          R.anim.anim_slide_down_exit
        );
      }
    }
  }
  
  public static void animActivitySlideLeft(@Nullable BaseActivity<?> activity) {
    if (activity != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        activity.overrideActivityTransition(
          Activity.OVERRIDE_TRANSITION_OPEN,
          R.anim.anim_slide_left_enter,
          R.anim.anim_slide_left_exit
        );
      } else {
        activity.overridePendingTransition(
          R.anim.anim_slide_left_enter,
          R.anim.anim_slide_left_exit
        );
      }
    }
  }
  
  public static void animActivitySwipeRight(@Nullable BaseActivity<?> activity) {
    if (activity != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        activity.overrideActivityTransition(
          Activity.OVERRIDE_TRANSITION_OPEN,
          R.anim.anim_swipe_right_enter,
          R.anim.anim_swipe_right_exit
        );
      } else {
        activity.overridePendingTransition(
          R.anim.anim_swipe_right_enter,
          R.anim.anim_swipe_right_exit
        );
      }
    }
  }
  
  public static void animActivitySlideUp(@Nullable BaseActivity<?> activity) {
    if (activity != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        activity.overrideActivityTransition(
          Activity.OVERRIDE_TRANSITION_OPEN,
          R.anim.anim_slide_up_enter,
          R.anim.anim_slide_up_exit
        );
      } else {
        activity.overridePendingTransition(
          R.anim.anim_slide_up_enter,
          R.anim.anim_slide_up_exit
        );
      }
    }
  }
  
  public static void animActivitySwipeLeft(@Nullable BaseActivity<?> activity) {
    if (activity != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        activity.overrideActivityTransition(
          Activity.OVERRIDE_TRANSITION_OPEN,
          R.anim.anim_swipe_left_enter,
          R.anim.anim_swipe_left_exit
        );
      } else {
        activity.overridePendingTransition(
          R.anim.anim_swipe_left_enter,
          R.anim.anim_swipe_left_exit
        );
      }
    }
  }
  
  public static void animActivitySlideRight(@Nullable BaseActivity<?> activity) {
    if (activity != null) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        activity.overrideActivityTransition(
          Activity.OVERRIDE_TRANSITION_OPEN,
          R.anim.anim_slide_in_left,
          R.anim.anim_slide_out_right
        );
      } else {
        activity.overridePendingTransition(
          R.anim.anim_slide_in_left,
          R.anim.anim_slide_out_right
        );
      }
    }
  }
  
  @Nullable
  public static ActivityOptionsCompat getMaterialSlideOptions(@Nullable BaseActivity<?> activity) {
    if (activity == null) return null;
    return ActivityOptionsCompat.makeCustomAnimation(
      activity,
      android.R.anim.slide_in_left,
      android.R.anim.slide_out_right
    );
  }
}