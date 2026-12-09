package org.fossify.gallery.activities

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Gavel
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import org.fossify.commons.activities.FAQActivity
import org.fossify.commons.activities.LicenseActivity
import org.fossify.commons.extensions.isExternalStorageManager
import org.fossify.commons.extensions.launchViewIntent
import org.fossify.commons.helpers.APP_FAQ
import org.fossify.commons.helpers.APP_ICON_IDS
import org.fossify.commons.helpers.APP_LAUNCHER_NAME
import org.fossify.commons.helpers.APP_LICENSES
import org.fossify.commons.helpers.LICENSE_APNG
import org.fossify.commons.helpers.LICENSE_CROPPER
import org.fossify.commons.helpers.LICENSE_EXOPLAYER
import org.fossify.commons.helpers.LICENSE_FILTERS
import org.fossify.commons.helpers.LICENSE_GESTURE_VIEWS
import org.fossify.commons.helpers.LICENSE_GIF_DRAWABLE
import org.fossify.commons.helpers.LICENSE_GLIDE
import org.fossify.commons.helpers.LICENSE_PATTERN
import org.fossify.commons.helpers.LICENSE_PICASSO
import org.fossify.commons.helpers.LICENSE_REPRINT
import org.fossify.commons.helpers.LICENSE_RTL
import org.fossify.commons.helpers.LICENSE_SANSELAN
import org.fossify.commons.helpers.LICENSE_SUBSAMPLING
import org.fossify.commons.helpers.isRPlus
import org.fossify.commons.models.FAQItem
import org.fossify.gallery.BuildConfig
import org.fossify.gallery.R
import org.fossify.gallery.ui.connectedSegmentedShape
import org.fossify.gallery.ui.theme.GalleryExpressiveTheme
import org.fossify.commons.R as CommonsR

private data class AboutLinkItem(
    val labelRes: Int,
    val icon: ImageVector,
    val external: Boolean,
    val onClick: () -> Unit,
)

class AboutActivity : SimpleActivity() {
    @OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            GalleryExpressiveTheme {
                val colors = MaterialTheme.colorScheme
                val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
                val links = listOf(
                    AboutLinkItem(R.string.about_source, Icons.Rounded.Code, true) { launchViewIntent(FORK_URL) },
                    AboutLinkItem(R.string.about_releases, Icons.Rounded.NewReleases, true) {
                        launchViewIntent("$FORK_URL/releases")
                    },
                    AboutLinkItem(R.string.about_upstream, Icons.Rounded.AccountTree, true) {
                        launchViewIntent("https://github.com/FossifyOrg/Gallery")
                    },
                    AboutLinkItem(
                        CommonsR.string.frequently_asked_questions,
                        Icons.AutoMirrored.Rounded.HelpOutline,
                        false,
                        ::openFaq,
                    ),
                    AboutLinkItem(CommonsR.string.privacy_policy, Icons.Rounded.Policy, true) {
                        launchViewIntent("https://www.fossify.org/policy/gallery")
                    },
                    AboutLinkItem(R.string.about_license, Icons.Rounded.Gavel, true) {
                        launchViewIntent("$FORK_URL/blob/HEAD/LICENSE")
                    },
                    AboutLinkItem(CommonsR.string.third_party_licences, Icons.Rounded.Description, false, ::openThirdPartyLicenses),
                )
                Scaffold(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(scrollBehavior.nestedScrollConnection),
                    containerColor = colors.surface,
                    topBar = {
                        MediumFlexibleTopAppBar(
                            title = { Text(stringResource(CommonsR.string.about)) },
                            navigationIcon = {
                                IconButton(onClick = ::finish) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(CommonsR.string.back))
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = colors.surface,
                                scrolledContainerColor = colors.surfaceContainer,
                            ),
                            scrollBehavior = scrollBehavior,
                        )
                    },
                ) { contentPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(contentPadding)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        Surface(
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                            shape = RoundedCornerShape(32.dp),
                            color = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer,
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(88.dp)
                                        .clip(MaterialShapes.Cookie9Sided.toShape())
                                        .background(colorResource(R.color.launcher_background)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Image(
                                        painter = painterResource(R.drawable.ic_launcher_foreground),
                                        contentDescription = null,
                                        modifier = Modifier.size(82.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMediumEmphasized,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.semantics { heading() },
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = colors.surfaceContainerLowest,
                                    contentColor = colors.onSurface,
                                ) {
                                    Text(
                                        text = stringResource(CommonsR.string.version_placeholder, BuildConfig.VERSION_NAME),
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.about_description),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.onPrimaryContainer.copy(alpha = 0.84f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp),
                                )
                                Text(
                                    text = packageName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.onPrimaryContainer.copy(alpha = 0.68f),
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.widthIn(max = 680.dp).fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            links.forEachIndexed { index, item ->
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = connectedSegmentedShape(index, links.size),
                                    color = colors.surfaceContainer,
                                    contentColor = colors.onSurface,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 56.dp)
                                            .clickable(role = Role.Button, onClick = item.onClick)
                                            .padding(horizontal = 18.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(CircleShape)
                                                .background(colors.secondaryContainer),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = item.icon,
                                                contentDescription = null,
                                                tint = colors.onSecondaryContainer,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                        Text(
                                            text = stringResource(item.labelRes),
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Icon(
                                            imageVector = if (item.external) {
                                                Icons.AutoMirrored.Rounded.OpenInNew
                                            } else {
                                                Icons.AutoMirrored.Rounded.KeyboardArrowRight
                                            },
                                            contentDescription = null,
                                            tint = colors.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openFaq() {
        val faqItems = arrayListOf(
            FAQItem(R.string.faq_3_title, R.string.faq_3_text),
            FAQItem(R.string.faq_12_title, R.string.faq_12_text),
            FAQItem(R.string.faq_7_title, R.string.faq_7_text),
            FAQItem(R.string.faq_14_title, R.string.faq_14_text),
            FAQItem(R.string.faq_1_title, R.string.faq_1_text),
            FAQItem(CommonsR.string.faq_5_title_commons, CommonsR.string.faq_5_text_commons),
            FAQItem(R.string.faq_5_title, R.string.faq_5_text),
            FAQItem(R.string.faq_4_title, R.string.faq_4_text),
            FAQItem(R.string.faq_6_title, R.string.faq_6_text),
            FAQItem(R.string.faq_8_title, R.string.faq_8_text),
            FAQItem(R.string.faq_10_title, R.string.faq_10_text),
            FAQItem(R.string.faq_11_title, R.string.faq_11_text),
            FAQItem(R.string.faq_13_title, R.string.faq_13_text),
            FAQItem(R.string.faq_15_title, R.string.faq_15_text),
            FAQItem(R.string.faq_2_title, R.string.faq_2_text),
            FAQItem(R.string.faq_18_title, R.string.faq_18_text),
            FAQItem(CommonsR.string.faq_9_title_commons, CommonsR.string.faq_9_text_commons),
        )

        if (resources.getBoolean(CommonsR.bool.is_google_play_build)) {
            faqItems.add(FAQItem(CommonsR.string.faq_2_title_commons, CommonsR.string.faq_2_text_commons))
            faqItems.add(FAQItem(CommonsR.string.faq_6_title_commons, CommonsR.string.faq_6_text_commons))
            faqItems.add(FAQItem(CommonsR.string.faq_7_title_commons, CommonsR.string.faq_7_text_commons))
            faqItems.add(FAQItem(CommonsR.string.faq_10_title_commons, CommonsR.string.faq_10_text_commons))
        }

        if (isRPlus() && !isExternalStorageManager()) {
            faqItems.add(0, FAQItem(R.string.faq_16_title, "${getString(R.string.faq_16_text)} ${getString(R.string.faq_16_text_extra)}"))
            faqItems.add(1, FAQItem(R.string.faq_17_title, R.string.faq_17_text))
            faqItems.removeIf { it.text == R.string.faq_7_text }
            faqItems.removeIf { it.text == R.string.faq_14_text }
            faqItems.removeIf { it.text == R.string.faq_8_text }
        }

        startActivity(Intent(this, FAQActivity::class.java).apply {
            putExtra(APP_ICON_IDS, getAppIconIDs())
            putExtra(APP_LAUNCHER_NAME, getAppLauncherName())
            putExtra(APP_FAQ, faqItems)
        })
    }

    private fun openThirdPartyLicenses() {
        val licenses = LICENSE_GLIDE or LICENSE_CROPPER or LICENSE_RTL or LICENSE_SUBSAMPLING or LICENSE_PATTERN or LICENSE_REPRINT or LICENSE_GIF_DRAWABLE or
            LICENSE_PICASSO or LICENSE_EXOPLAYER or LICENSE_SANSELAN or LICENSE_FILTERS or LICENSE_GESTURE_VIEWS or LICENSE_APNG
        startActivity(Intent(this, LicenseActivity::class.java).apply {
            putExtra(APP_ICON_IDS, getAppIconIDs())
            putExtra(APP_LAUNCHER_NAME, getAppLauncherName())
            putExtra(APP_LICENSES, licenses)
        })
    }

    private companion object {
        const val FORK_URL = "https://github.com/ch7amada/Gallery-Expressive"
    }
}
