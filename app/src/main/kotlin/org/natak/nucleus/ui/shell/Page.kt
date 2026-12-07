package org.natak.nucleus.ui.shell

import androidx.compose.runtime.Composable
import org.natak.nucleus.data.Prefs
import org.natak.nucleus.net.NodeApi

/**
 * One dashboard page, mirroring an entry of `const PAGES` in V3_OS
 * nucleusd/web/app.js: title, help key (manual page, optionally "#<section>"),
 * dynamic refresh interval (ms) and a build() that returns the item model.
 */
class PageDef(
  val key: String,
  val title: String,
  val help: String,
  val dynamic: Long? = null,
  val build: suspend (PageCtx) -> List<Item>,
)

/** What a page's build() gets: the API, local storage and nav params. */
class PageCtx(val api: NodeApi, val prefs: Prefs, val params: Any?)

/**
 * Item types the shell renders (web: nav / button / fselect / fnum / ftext /
 * content / compose). More types are added as the pages that need them are
 * built.
 */
sealed interface Item {
  /** Selectable row that opens another page. */
  data class Nav(val label: String, val to: String, val params: Any? = null) : Item

  /** Static, non-selectable content (web: raw html). */
  class Content(val body: @Composable () -> Unit) : Item
}
