package coreUtils.library.networks;

import android.webkit.URLUtil;

/**
 * Utility class providing a comprehensive list of top-level domains (TLDs)
 * and country-code TLDs (ccTLDs) for URL validation, domain extraction,
 * and URL parsing operations.
 *
 * <p><strong>Domain categories:</strong>
 * <ul>
 * <li>Generic TLDs: .com, .net, .org, .io, .co, .biz, .info, .mobi, .name, .pro, etc.</li>
 * <li>Sponsored TLDs: .aero, .asia, .cat, .coop, .jobs, .museum, .post</li>
 * <li>Country-code TLDs: .in, .us, .uk, .de, .fr, .jp, .cn, .au, .br, etc.</li>
 * <li>Second-level domains: .co.uk, .com.au, .gov.in, .co.in, etc.</li>
 * <li>Restricted TLDs: .edu, .gov, .mil</li>
 * </ul>
 *
 * <p>This class is used by URL normalization and extraction utilities to
 * identify valid domain structures and handle country-specific domain patterns.
 *
 * @see URLUtil
 * @see NetworkUtils#normalizeUrl(String)
 * @see NetworkUtils#extractUniqueDomains(String[])
 */
public final class URLDomains {

  /**
   * A comprehensive list of top-level domains (TLDs) and country-code TLDs (ccTLDs)
   * used for URL validation, domain extraction, and parsing operations.
   *
   * <p><strong>Categories included:</strong>
   * <ul>
   * <li>Generic TLDs: .com, .net, .org, .io, .co, .biz, .info, .mobi, etc.</li>
   * <li>Sponsored TLDs: .aero, .asia, .cat, .coop, .jobs, .museum, .post</li>
   * <li>Country-code TLDs: .in, .us, .uk, .de, .fr, .jp, .cn, .au, .br, etc.</li>
   * <li>Second-level domains: .co.uk, .com.au, .gov.in, .co.in, etc.</li>
   * <li>Restricted TLDs: .edu, .gov, .mil</li>
   * </ul>
   *
   * <p>This list is used by URL normalization and domain extraction utilities to
   * identify valid domain structures and handle country-specific domain patterns.
   *
   * @see URLUtil
   * @see URLUtility#normalizeUrl(String)
   */
  public static final String[] TOP_LEVEL_DOMAINS = {
      ".com", ".net", ".org", ".io", ".co", ".biz", ".info", ".mobi", ".name", ".pro",
      ".tel", ".travel", ".xxx", ".aero", ".asia", ".cat", ".coop", ".jobs", ".museum",
      ".post", ".ac", ".ad", ".ae", ".af", ".ag", ".ai", ".al", ".am", ".ao", ".aq",
      ".at", ".au", ".aw", ".ax", ".az", ".ba", ".bb", ".bd", ".be", ".bf", ".bg", ".bh",
      ".bi", ".bj", ".bl", ".bm", ".bn", ".bo", ".bq", ".br", ".bs", ".bt", ".bv", ".bw",
      ".by", ".bz", ".ca", ".cc", ".cd", ".cf", ".cg", ".ch", ".ci", ".ck", ".cl", ".cm",
      ".cn", ".co", ".cr", ".cu", ".cv", ".cw", ".cx", ".cy", ".cz", ".de", ".dj", ".dk",
      ".dm", ".do", ".dz", ".ec", ".ee", ".eg", ".eh", ".er", ".es", ".et", ".eu", ".fi",
      ".fj", ".fk", ".fm", ".fo", ".fr", ".ga", ".gb", ".gd", ".ge", ".gf", ".gg", ".gh",
      ".gi", ".gl", ".gm", ".gn", ".gp", ".gq", ".gr", ".gt", ".gu", ".gw", ".gy", ".hk",
      ".hm", ".hn", ".hr", ".ht", ".hu", ".id", ".ie", ".il", ".im", ".in", ".io", ".iq",
      ".ir", ".is", ".it", ".je", ".jm", ".jo", ".jp", ".ke", ".kg", ".kh", ".ki", ".km",
      ".kn", ".kp", ".kr", ".kw", ".ky", ".kz", ".la", ".lb", ".lc", ".li", ".lk", ".lr",
      ".ls", ".lt", ".lu", ".lv", ".ly", ".ma", ".mc", ".md", ".me", ".mf", ".mg", ".mh",
      ".mk", ".ml", ".mm", ".mn", ".mo", ".mp", ".mq", ".mr", ".ms", ".mt", ".mu", ".mv",
      ".mw", ".mx", ".my", ".mz", ".na", ".nc", ".ne", ".nf", ".ng", ".ni", ".nl", ".no",
      ".np", ".nr", ".nu", ".nz", ".om", ".pa", ".pe", ".pf", ".pg", ".ph", ".pk", ".pl",
      ".pm", ".pn", ".pr", ".ps", ".pt", ".pw", ".py", ".qa", ".re", ".ro", ".rs", ".ru",
      ".rw", ".sa", ".sb", ".sc", ".sd", ".se", ".sg", ".sh", ".si", ".sj", ".sk", ".sl",
      ".sm", ".sn", ".so", ".sr", ".ss", ".st", ".su", ".sv", ".sx", ".sy", ".sz", ".tc",
      ".td", ".tf", ".tg", ".th", ".tj", ".tk", ".tl", ".tm", ".tn", ".to", ".tr", ".tt",
      ".tv", ".tw", ".tz", ".ua", ".ug", ".uk", ".us", ".uy", ".uz", ".va", ".vc", ".ve",
      ".vg", ".vi", ".vn", ".vu", ".wf", ".ws", ".ye", ".yt", ".za", ".zm", ".zw", ".com.au",
      ".com.br", ".com.cn", ".com.fr", ".com.de", ".com.in", ".com.jp", ".com.mx", ".com.ru",
      ".com.uk", ".gov.au", ".gov.br", ".gov.cn", ".gov.fr", ".gov.de", ".gov.in", ".gov.jp",
      ".gov.mx", ".gov.ru", ".gov.uk", ".co.uk", ".co.in", ".co.jp", ".co.za", ".co.nz",
      ".co.il", ".co.kr", ".eu", ".asia", ".africa", ".edu", ".gov", ".mil", ".ar", ".as",
  };
}