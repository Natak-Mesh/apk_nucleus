package org.natak.nucleus.ui.shell

/** Text colour class (web: class="ok" / "off" / "warn", .k / .hint = secondary). */
enum class C { Plain, Ok, Off, Warn, Dim }

/** One run of text (web: plain / <b> / <span class> / <a href>). */
data class Span(val text: String, val bold: Boolean = false, val cls: C = C.Plain, val url: String? = null)

typealias Txt = List<Span>

/** Cell of a content table (web: <td class colspan>). Lines are joined with <br>. */
data class Cell(val lines: List<Txt>, val cls: C = C.Plain, val colspan: Int = 1)

/**
 * Read-only content (web: the `content` item's html). Each block is one of the
 * html shapes app.js builds, styled like cli.css (rendered in ContentView.kt).
 */
sealed interface Block {
  /** web: <div class="page-title" style="padding-left:0"> */
  data class Title(val text: String) : Block

  /** web: <div class="hint"> */
  data class Hint(val txt: Txt) : Block

  /** web: <div class="ok|off|warn"> */
  data class Line(val txt: Txt, val cls: C = C.Plain) : Block

  /** web: <div class="rf-alert"> */
  data class Alert(val txt: Txt) : Block

  /** web: <div class="kv"><span class="k">k</span><span>v</span></div> */
  data class KV(val k: String, val v: Txt, val cls: C = C.Plain) : Block

  /** web: <div class="kv"><span>…</span><span>…</span></div> (no key column) */
  data class Spans(val parts: List<Txt>) : Block

  /** web: <table> (head = <th> row, or null) */
  data class Table(val head: List<String>?, val rows: List<List<Cell>>, val boldHead: Boolean = false) : Block

  /** web: <pre> */
  data class Pre(val text: String) : Block

  /** web: <div class="qr"><svg> — the node's QR SVG (one path of squares). */
  data class Qr(val svg: String) : Block

  /** web: <details><summary> — open state kept by the page across rebuilds. */
  class Details(val summary: String, val open: () -> Boolean, val onToggle: (Boolean) -> Unit, val inner: List<Block>) :
    Block

  /** web: m73Head() — a non-selectable section-header row. */
  data class Section(val text: String) : Block

  /** Content that re-renders from snapshot state without a page rebuild (web: S.redraw / DOM writes). */
  class Dyn(val render: () -> List<Block>) : Block

  /** App-only: monitor mesh view — peers per radio with next-hop routes nested (MeshView.kt). */
  data class Mesh(val view: MeshState) : Block

  /** App-only: monitor Meshtastic nodes with heard dot + SNR bars (MeshView.kt). */
  data class Lora(val nodes: List<LoraNode>) : Block
}

// ── Small builders (keep page code close to the web's html strings) ──
fun t(text: String, cls: C = C.Plain) = Span(text, cls = cls)

fun b(text: String, cls: C = C.Plain) = Span(text, bold = true, cls = cls)

fun link(text: String, url: String) = Span(text, bold = true, url = url)

fun tx(vararg parts: Any): Txt = parts.map { if (it is Span) it else Span(it.toString()) }

fun cell(text: String, cls: C = C.Plain, colspan: Int = 1) = Cell(listOf(listOf(Span(text))), cls, colspan)

/** Collects blocks for one `content` item. */
class ContentBuilder {
  val out = mutableListOf<Block>()

  fun title(s: String) {
    out += Block.Title(s)
  }

  fun hint(vararg parts: Any) {
    out += Block.Hint(tx(*parts))
  }

  fun line(text: String, cls: C = C.Plain) {
    out += Block.Line(listOf(Span(text)), cls)
  }

  fun lineTx(cls: C, vararg parts: Any) {
    out += Block.Line(tx(*parts), cls)
  }

  fun ok(s: String) = line(s, C.Ok)

  fun off(s: String) = line(s, C.Off)

  fun warn(s: String) = line(s, C.Warn)

  fun alert(vararg parts: Any) {
    out += Block.Alert(tx(*parts))
  }

  fun kv(k: String, v: String?, cls: C = C.Plain) {
    out += Block.KV(k, listOf(Span(v ?: "—")), cls)
  }

  fun kvTx(k: String, vararg parts: Any) {
    out += Block.KV(k, tx(*parts))
  }

  fun spans(vararg parts: Txt) {
    out += Block.Spans(parts.toList())
  }

  fun table(head: List<String>?, rows: List<List<Cell>>, boldHead: Boolean = false) {
    out += Block.Table(head, rows, boldHead)
  }

  fun pre(s: String) {
    out += Block.Pre(s)
  }

  fun add(b: Block) {
    out += b
  }

  fun addAll(bs: List<Block>) {
    out += bs
  }
}

fun blocks(build: ContentBuilder.() -> Unit): List<Block> = ContentBuilder().apply(build).out

fun content(build: ContentBuilder.() -> Unit): Item.Content = Item.Content(blocks(build))