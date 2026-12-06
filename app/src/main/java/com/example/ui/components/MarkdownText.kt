package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGemiColors

/**
 * Small dependency-free Markdown renderer for assistant answers, so users see clean typography
 * instead of raw asterisks, backticks, fences and LaTeX-ish escapes.
 */
@Composable
fun MarkdownText(
  text: String,
  color: Color,
  fontSize: TextUnit = 15.sp,
  lineHeight: TextUnit = 22.sp,
  modifier: Modifier = Modifier,
) {
  val colors = LocalGemiColors.current
  val normalized = remember(text) { normalizeMarkdown(text) }
  val blocks = remember(normalized) { parseBlocks(normalized) }

  Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    blocks.forEach { block ->
      when (block) {
        is MdBlock.Code -> {
          Column(
            modifier =
              Modifier.fillMaxWidth()
                .background(
                  if (colors.isGlass) Color(0x33101828) else Color(0xFF0F1218),
                  RoundedCornerShape(10.dp),
                )
                .padding(10.dp)
                .horizontalScroll(rememberScrollState())
          ) {
            if (block.language.isNotBlank()) {
              Text(
                text = block.language.uppercase(),
                color = colors.mutedPlaceholder,
                fontSize = 9.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
            Text(
              text = block.code,
              color = Color(0xFFD6E2FF),
              fontSize = (fontSize.value - 2.5f).sp,
              lineHeight = (lineHeight.value - 3f).sp,
              fontFamily = FontFamily.Monospace,
            )
          }
        }
        is MdBlock.Heading -> {
          Text(
            text = inline(block.text, colors.brandBlue),
            color = color,
            fontSize = when (block.level) {
              1 -> (fontSize.value + 6f).sp
              2 -> (fontSize.value + 3f).sp
              else -> (fontSize.value + 1f).sp
            },
            lineHeight = (lineHeight.value + 4f).sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(top = 4.dp),
          )
        }
        is MdBlock.Bullet -> {
          Row(modifier = Modifier.fillMaxWidth()) {
            Text(
              text = if (block.ordered) "${block.index}." else "\u2022",
              color = colors.brandBlue,
              fontSize = fontSize,
              lineHeight = lineHeight,
              modifier = Modifier.padding(end = 8.dp),
            )
            Text(
              text = inline(block.text, colors.brandBlue),
              color = color,
              fontSize = fontSize,
              lineHeight = lineHeight,
            )
          }
        }
        is MdBlock.Quote -> {
          Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
            Box(
              modifier =
                Modifier.width(3.dp)
                  .fillMaxHeight()
                  .background(colors.brandBlue.copy(alpha = 0.6f), RoundedCornerShape(2.dp))
            )
            Spacer(Modifier.width(10.dp))
            Text(
              text = inline(block.text, colors.brandBlue),
              color = colors.mutedPlaceholder,
              fontSize = fontSize,
              lineHeight = lineHeight,
              fontStyle = FontStyle.Italic,
            )
          }
        }
        is MdBlock.Rule -> {
          Box(
            modifier =
              Modifier.fillMaxWidth()
                .padding(vertical = 3.dp)
                .height(1.dp)
                .background(colors.cardBorder)
          )
        }
        is MdBlock.Paragraph -> {
          Text(
            text = inline(block.text, colors.brandBlue),
            color = color,
            fontSize = fontSize,
            lineHeight = lineHeight,
          )
        }
        is MdBlock.Table -> {
          Text(
            text = block.text,
            color = color,
            fontSize = (fontSize.value - 2.5f).sp,
            lineHeight = (lineHeight.value - 3f).sp,
            fontFamily = FontFamily.Monospace,
            modifier =
              Modifier.fillMaxWidth()
                .background(if (colors.isGlass) Color(0x22101828) else Color(0xFF0F1218), RoundedCornerShape(8.dp))
                .padding(8.dp)
                .horizontalScroll(rememberScrollState()),
          )
        }
      }
    }
  }
}

private sealed interface MdBlock {
  data class Paragraph(val text: String) : MdBlock
  data class Heading(val level: Int, val text: String) : MdBlock
  data class Bullet(val text: String, val ordered: Boolean, val index: Int) : MdBlock
  data class Quote(val text: String) : MdBlock
  data class Code(val code: String, val language: String) : MdBlock
  data class Table(val text: String) : MdBlock
  data object Rule : MdBlock
}

private fun normalizeMarkdown(raw: String): String {
  var out = raw.replace("\r\n", "\n").replace("\r", "\n")
  // Literal escape sequences coming back from JSON-ish answers.
  out = out.replace("\\n", "\n").replace("\\t", "  ").replace("\\\"", "\"")
  // LaTeX delimiters and simple commands the model sometimes leaks into plain text.
  out = out.replace("\\(", "").replace("\\)", "").replace("\\[", "").replace("\\]", "")
  out = out.replace(Regex("\\\\[a-zA-Z]+"), "")
  // Stray HTML tags and zero-width characters.
  out = out.replace(Regex("</?[a-zA-Z][^>]*>"), "")
  out = out.replace(Regex("[\\u200B-\\u200D\\uFEFF]"), "")
  // Escaped markdown markers.
  out = out.replace(Regex("\\\\([*_`#>-])"), "$1")
  return out.trim()
}

private fun parseBlocks(text: String): List<MdBlock> {
  val blocks = mutableListOf<MdBlock>()
  val lines = text.split("\n")
  val paragraph = StringBuilder()
  var i = 0

  fun flushParagraph() {
    if (paragraph.isNotBlank()) {
      blocks += MdBlock.Paragraph(paragraph.toString().trim())
      paragraph.clear()
    }
  }

  while (i < lines.size) {
    val line = lines[i]
    val trimmed = line.trim()

    when {
      trimmed.startsWith("```") -> {
        flushParagraph()
        val language = trimmed.removePrefix("```").trim()
        val code = StringBuilder()
        i++
        while (i < lines.size && !lines[i].trim().startsWith("```")) {
          if (code.isNotEmpty()) code.append('\n')
          code.append(lines[i])
          i++
        }
        blocks += MdBlock.Code(code.toString(), language)
      }
      trimmed.startsWith("|") && trimmed.endsWith("|") -> {
        flushParagraph()
        val table = StringBuilder()
        while (i < lines.size && lines[i].trim().startsWith("|")) {
          if (table.isNotEmpty()) table.append('\n')
          table.append(lines[i].trim())
          i++
        }
        blocks += MdBlock.Table(table.toString())
        continue
      }
      trimmed.startsWith("#") -> {
        flushParagraph()
        val level = trimmed.takeWhile { it == '#' }.length.coerceAtMost(3)
        blocks += MdBlock.Heading(level, trimmed.drop(level).trim())
      }
      trimmed.length >= 3 && (trimmed.all { it == '-' } || trimmed.all { it == '*' } || trimmed.all { it == '_' }) -> {
        flushParagraph()
        blocks += MdBlock.Rule
      }
      trimmed.startsWith(">") -> {
        flushParagraph()
        blocks += MdBlock.Quote(trimmed.removePrefix(">").trim())
      }
      Regex("^([-*+•])\\s+").containsMatchIn(trimmed) -> {
        flushParagraph()
        blocks += MdBlock.Bullet(trimmed.replaceFirst(Regex("^([-*+•])\\s+"), ""), ordered = false, index = 0)
      }
      Regex("^\\d{1,2}[.)]\\s+").containsMatchIn(trimmed) -> {
        flushParagraph()
        val marker = Regex("^\\d{1,2}").find(trimmed)?.value?.toIntOrNull() ?: 1
        blocks += MdBlock.Bullet(trimmed.replaceFirst(Regex("^\\d{1,2}[.)]\\s+"), ""), ordered = true, index = marker)
      }
      trimmed.isEmpty() -> flushParagraph()
      else -> {
        if (paragraph.isNotEmpty()) paragraph.append('\n')
        paragraph.append(trimmed)
      }
    }
    i++
  }
  flushParagraph()
  return blocks
}

private fun inline(raw: String, accent: Color): AnnotatedString = buildAnnotatedString {
  val builder = this
  fun styled(style: SpanStyle, body: () -> Unit) {
    builder.pushStyle(style)
    body()
    builder.pop()
  }
  var i = 0
  while (i < raw.length) {
    val c = raw[i]
    when {
      c == '`' -> {
        val end = raw.indexOf('`', i + 1)
        if (end > i) {
          styled(
            SpanStyle(
              fontFamily = FontFamily.Monospace,
              background = Color(0x332E3A52),
              color = Color(0xFFCBD8F5),
            )
          ) { append(raw.substring(i + 1, end)) }
          i = end + 1
          continue
        }
        append(c)
        i++
      }
      raw.startsWith("**", i) || raw.startsWith("__", i) -> {
        val marker = raw.substring(i, i + 2)
        val end = raw.indexOf(marker, i + 2)
        if (end > i) {
          styled(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(inline(raw.substring(i + 2, end), accent))
          }
          i = end + 2
          continue
        }
        append(marker)
        i += 2
      }
      raw.startsWith("~~", i) -> {
        val end = raw.indexOf("~~", i + 2)
        if (end > i) {
          styled(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
            append(inline(raw.substring(i + 2, end), accent))
          }
          i = end + 2
          continue
        }
        append("~~")
        i += 2
      }
      c == '[' -> {
        val close = raw.indexOf(']', i)
        val open = if (close > 0) raw.indexOf('(', close) else -1
        val endUrl = if (open == close + 1) raw.indexOf(')', open) else -1
        if (close > i && open == close + 1 && endUrl > open) {
          val label = raw.substring(i + 1, close)
          styled(SpanStyle(color = accent, textDecoration = TextDecoration.Underline)) {
            append(label.ifBlank { raw.substring(open + 1, endUrl) })
          }
          i = endUrl + 1
          continue
        }
        append(c)
        i++
      }
      c == '*' || c == '_' -> {
        val end = raw.indexOf(c, i + 1)
        if (end > i + 1) {
          styled(SpanStyle(fontStyle = FontStyle.Italic)) {
            append(inline(raw.substring(i + 1, end), accent))
          }
          i = end + 1
          continue
        }
        append(c)
        i++
      }
      else -> {
        append(c)
        i++
      }
    }
  }
}
