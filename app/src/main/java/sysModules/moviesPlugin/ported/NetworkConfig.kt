package sysModules.moviesPlugin.ported

import android.content.Context
import com.nextgen.movieplugin.app
import com.lagradost.nicehttp.Requests
import com.lagradost.nicehttp.ignoreAllSSLErrors
import okhttp3.Cache
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.File
import java.net.InetAddress

/**
 * Initializes the application's HTTP client with default settings.
 * This method creates a new OkHttpClient using {@link #buildDefaultClient(Context)}
 * and assigns it to the {@code baseClient} property of the Requests instance.
 *
 * @param context The application context used for cache directory setup.
 */
fun Requests.initClient(context: Context) {
  this.baseClient = buildDefaultClient(context)
}

/**
 * Initializes the application's HTTP client with optional SSL ignoring.
 * This method creates a new OkHttpClient using the full version of
 * {@link #buildDefaultClient(Context, Boolean)} and assigns it to the
 * {@code baseClient} property of the Requests instance.
 *
 * @param context   The application context used for cache directory setup.
 * @param ignoreSSL If true, SSL errors are ignored (useful for testing).
 */
fun Requests.initClient(context: Context, ignoreSSL: Boolean = false) {
  this.baseClient = buildDefaultClient(context, ignoreSSL)
}

/**
 * Builds a default OkHttpClient with standard configuration including
 * redirect following and HTTP caching. This is a convenience overload
 * that delegates to the full version with SSL ignoring disabled.
 *
 * @param context The application context used for cache directory setup.
 * @return A configured OkHttpClient instance.
 */
fun buildDefaultClient(context: Context): OkHttpClient {
  return buildDefaultClient(context, false)
}

/**
 * Builds a default OkHttpClient with optional SSL error ignoring.
 * This method configures the client with:
 * <ul>
 * <li>Redirect following enabled.</li>
 * <li>SSL redirect following enabled.</li>
 * <li>HTTP cache with 50MB capacity in the app's cache directory.</li>
 * <li>Optional SSL error ignoring for development or testing.</li>
 * </ul>
 *
 * @param context   The application context used for cache directory setup.
 * @param ignoreSSL If true, SSL errors are ignored (useful for testing).
 * @return A configured OkHttpClient instance.
 */
fun buildDefaultClient(context: Context, ignoreSSL: Boolean = false): OkHttpClient {
  val baseClient = OkHttpClient.Builder()
    .followRedirects(true)
    .followSslRedirects(true)
    .apply {
      if (ignoreSSL) {
        ignoreAllSSLErrors()
      }
    }
    .cache(
      Cache(
        directory = File(context.cacheDir, "http_cache"),
        maxSize = 50L * 1024L * 1024L
      )
    )
    .build()
  return baseClient
}

/**
 * Configures the application's network client by initializing the
 * global app client with the provided context. This is the main
 * entry point for network configuration in the application.
 *
 * <p>This function delegates to {@link AppClient#initClient(Context)}
 * to set up the OkHttp client with the appropriate settings, interceptors,
 * and DNS configurations.
 *
 * @param context The application context used for initialization.
 */
fun configureAppClient(context: Context) {
  app.initClient(context)
}

/**
 * Adds a generic DNS over HTTPS (DoH) resolver to the OkHttpClient
 * builder. This function configures the client to use a specific
 * DoH server with bootstrap DNS IPs for initial resolution.
 *
 * <p>The DoH resolver is built using the provided URL and bootstrap
 * IP addresses. The client used for DNS resolution is the current
 * builder instance, ensuring proper configuration.
 *
 * @param url The DNS over HTTPS server URL (e.g., "https://dns.google/dns-query").
 * @param ips The bootstrap DNS IP addresses to use for initial resolution.
 * @return The OkHttpClient.Builder instance for method chaining.
 */
fun OkHttpClient.Builder.addGenericDns(url: String, ips: List<String>) = dns(
  DnsOverHttps
    .Builder()
    .client(build())
    .url(url.toHttpUrl())
    .bootstrapDnsHosts(
      ips.map { InetAddress.getByName(it) }
    )
    .build()
)

/**
 * Configures the OkHttpClient to use DNS over HTTPS (DoH) with the
 * Google Public DNS resolver. Google Public DNS is a fast and reliable
 * DNS service with global infrastructure.
 *
 * <p>Primary: 8.8.4.4, Secondary: 8.8.8.8
 *
 * @return The OkHttpClient.Builder instance for method chaining.
 */
fun OkHttpClient.Builder.addGoogleDns() = addGenericDns(
  "https://dns.google/dns-query",
  listOf("8.8.4.4", "8.8.8.8")
)

/**
 * Configures the OkHttpClient to use DNS over HTTPS (DoH) with the
 * Cloudflare DNS resolver. Cloudflare DNS is a fast, privacy-focused
 * DNS service with support for both IPv4 and IPv6.
 *
 * <p>IPv4: 1.1.1.1, 1.0.0.1 | IPv6: 2606:4700:4700::1111, 2606:4700:4700::1001
 *
 * @return The OkHttpClient.Builder instance for method chaining.
 */
fun OkHttpClient.Builder.addCloudFlareDns() = addGenericDns(
  "https://cloudflare-dns.com/dns-query",
  listOf("1.1.1.1", "1.0.0.1", "2606:4700:4700::1111", "2606:4700:4700::1001")
)

/**
 * Configures the OkHttpClient to use DNS over HTTPS (DoH) with the
 * AdGuard DNS resolver. AdGuard DNS is a privacy-focused DNS service
 * that blocks ads, trackers, and malicious domains.
 *
 * <p>Primary: 94.140.14.140, Secondary: 94.140.14.141
 *
 * @return The OkHttpClient.Builder instance for method chaining.
 */
fun OkHttpClient.Builder.addAdGuardDns() = addGenericDns(
  "https://dns.adguard.com/dns-query",
  listOf("94.140.14.140", "94.140.14.141")
)

/**
 * Configures the OkHttpClient to use DNS over HTTPS (DoH) with the
 * DNS.WATCH resolver. DNS.WATCH is a privacy-focused DNS service that
 * supports DNSSEC and does not log queries.
 *
 * <p>Primary: 84.200.69.80, Secondary: 84.200.70.40
 *
 * @return The OkHttpClient.Builder instance for method chaining.
 */
fun OkHttpClient.Builder.addDNSWatchDns() = addGenericDns(
  "https://resolver2.dns.watch/dns-query",
  listOf("84.200.69.80", "84.200.70.40")
)

/**
 * Configures the OkHttpClient to use DNS over HTTPS (DoH) with the
 * Quad9 DNS resolver. Quad9 is a security-focused DNS service that
 * blocks malicious domains and protects against phishing and malware.
 *
 * <p>Primary: 9.9.9.9, Secondary: 149.112.112.112
 *
 * @return The OkHttpClient.Builder instance for method chaining.
 */
fun OkHttpClient.Builder.addQuad9Dns() = addGenericDns(
  "https://dns.quad9.net/dns-query",
  listOf("9.9.9.9", "149.112.112.112")
)

/**
 * Configures the OkHttpClient to use DNS over HTTPS (DoH) with the
 * DNS.SB resolver. DNS.SB is a privacy-respecting DNS service with
 * no logging and supports DNSSEC.
 *
 * <p>Primary: 185.222.222.222, Secondary: 45.11.45.11
 *
 * @return The OkHttpClient.Builder instance for method chaining.
 */
fun OkHttpClient.Builder.addDnsSbDns() = addGenericDns(
  "https://doh.dns.sb/dns-query",
  listOf("185.222.222.222", "45.11.45.11")
)

/**
 * Configures the OkHttpClient to use DNS over HTTPS (DoH) with the
 * Canadian Shield DNS resolver. Canadian Shield is a privacy-focused
 * DNS service operated by the Canadian Internet Registration Authority
 * (CIRA) that protects against malware and phishing.
 *
 * <p>Primary: 149.112.121.10, Secondary: 149.112.122.10
 *
 * @return The OkHttpClient.Builder instance for method chaining.
 */
fun OkHttpClient.Builder.addCanadianShieldDns() = addGenericDns(
  "https://private.canadianshield.cira.ca/dns-query",
  listOf("149.112.121.10", "149.112.122.10")
)
