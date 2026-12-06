package com.example

import com.example.ai.ProposalParser
import com.example.i18n.AppI18n
import com.example.model.FileActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GemiUnitTests {

  @Test
  fun `proposal parser extracts create delete export_pdf and run_command actions`() {
    val raw =
      """
      Here is your project:
      <gemi_action>{"action":"CREATE","path":"index.html","content":"<h1>Hi</h1>"}</gemi_action>
      <gemi_action>{"action":"DELETE","path":"old.txt"}</gemi_action>
      <gemi_action>{"action":"EXPORT_PDF","path":"summary.pdf","content":"Report body"}</gemi_action>
      <gemi_action>{"action":"RUN_COMMAND","path":"main.py","command":"python3 main.py"}</gemi_action>
      """.trimIndent()

    val parsed = ProposalParser.parse(raw, "proj_1")
    assertEquals("Here is your project:", parsed.cleanText)
    assertEquals(4, parsed.proposals.size)
    assertEquals(FileActionType.CREATE, parsed.proposals[0].actionType)
    assertEquals("index.html", parsed.proposals[0].relativePath)
    assertEquals(FileActionType.DELETE, parsed.proposals[1].actionType)
    assertEquals(FileActionType.EXPORT_PDF, parsed.proposals[2].actionType)
    assertEquals(FileActionType.RUN_COMMAND, parsed.proposals[3].actionType)
    assertEquals("python3 main.py", parsed.proposals[3].commandToRun)
  }

  @Test
  fun `i18n defaults to english and switches to spanish with time greetings`() {
    val en = AppI18n.forCode("en")
    assertEquals("Think", en.thinkLabel)
    assertEquals("Search", en.searchLabel)
    assertTrue(en.timeGreeting(14).contains("Good afternoon"))

    val es = AppI18n.forCode("es")
    assertEquals("Pensar", es.thinkLabel)
    assertEquals("Buscar", es.searchLabel)
    assertTrue(es.timeGreeting(14).contains("Buenas tardes"))
  }
}
