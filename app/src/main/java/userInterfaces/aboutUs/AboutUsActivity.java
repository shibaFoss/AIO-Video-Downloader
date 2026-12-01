package userInterfaces.aboutUs;

import android.content.Context;
import android.graphics.Color;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.text.HtmlCompat;

import com.tubeaio.R;
import com.tubeaio.databinding.ActivityAboutUsBinding;

import java.util.Locale;

import coreUtils.base.BaseActivity;
import coreUtils.library.process.IntentLinkHelper;
import coreUtils.library.process.LoggerUtils;
import coreUtils.library.process.VersionInfo;
import coreUtils.library.strings.StringHelper;
import coreUtils.library.views.ActivityAnimator;
import coreUtils.library.views.customs.StylizedToastView;

public class AboutUsActivity extends BaseActivity<ActivityAboutUsBinding> {
	
	private final LoggerUtils logger = LoggerUtils.from(getClass());
	
	@Override
	protected boolean shouldLockOrientation() {
		return true;
	}
	
	@Override
	protected void onBackButtonPress() {
		binding.btnBack.performClick();
	}
	
	@Override
	protected ActivityAboutUsBinding inflateBinding(LayoutInflater inflater) {
		return ActivityAboutUsBinding.inflate(inflater);
	}
	
	@Override
	protected void onLoadedLayout() {
		setupButtonsClicks();
		loadVersionInfo();
		loadUserAgreement();
	}
	
	private void setupButtonsClicks() {
		setupBackButton();
		setupWebsiteButton();
		setupSocialButtons();
	}
	
	private void setupBackButton() {
		binding.btnBack.setOnClickListener(view -> {
			try {
				logger.debug("Back button clicked");
				vibrate();
				finish();
				ActivityAnimator.animActivityFade(AboutUsActivity.this);
			} catch (Exception error) {
				logger.error("Error in back button click", error);
			}
		});
	}
	
	private void setupWebsiteButton() {
		binding.btnOpenSite.setOnClickListener(view -> {
			try {
				logger.debug("Open site button clicked");
				vibrate();
				Context context = getApplicationContext();
				String projectWebsite = String.valueOf(getText(R.string.url_home));
				IntentLinkHelper.openUrlInBrowser(context, projectWebsite);
			} catch (Exception error) {
				logger.error("Error opening site", error);
				vibrate();
				StylizedToastView.show(AboutUsActivity.this,
					getText(R.string.error_opening_site));
			}
		});
	}
	
	private void setupSocialButtons() {
		binding.btnWebsite.setOnClickListener(view -> {
			vibrate();
			String projectWebsite = String.valueOf(getText(R.string.url_home));
			IntentLinkHelper.openUrlInBrowser(this, projectWebsite);
		});
		
		binding.btnTwitter.setOnClickListener(view -> {
			vibrate();
			String projectXHandle = String.valueOf(getText(R.string.url_project_twitter));
			IntentLinkHelper.openUrlInBrowser(this, projectXHandle);
		});
		
		binding.btnGithub.setOnClickListener(view -> {
			vibrate();
			String projectGithubPage = String.valueOf(getText(R.string.url_project_github));
			IntentLinkHelper.openUrlInBrowser(this, projectGithubPage);
		});
	}
	
	private void loadVersionInfo() {
		String versionName = VersionInfo.getVersionName(getApplicationContext());
		if (versionName == null || versionName.isEmpty()) {
			binding.tvVersion.setText("");
			return;
		}
		
		Locale locale = getResources().getConfiguration().getLocales().get(0);
		String localeDigits = StringHelper.formatLocaleDigits(versionName, locale);
		binding.tvVersion.setText(localeDigits);
	}
	
	private void loadUserAgreement() {
		TextView tvAgreement = binding.tvUserAgreement;
		tvAgreement.setText(HtmlCompat.fromHtml(
			getString(R.string.text_agreement_html),
			HtmlCompat.FROM_HTML_MODE_LEGACY));
		
		tvAgreement.setMovementMethod(LinkMovementMethod.getInstance());
		tvAgreement.setLinkTextColor(
			ContextCompat.getColor(this, R.color.color_secondary));
		tvAgreement.setHighlightColor(Color.TRANSPARENT);
	}
}
