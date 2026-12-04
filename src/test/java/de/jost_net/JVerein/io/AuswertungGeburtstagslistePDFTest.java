/**********************************************************************
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT
 * ANY WARRANTY; without even the implied warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR
 * PURPOSE. See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program. If not,
 * see <http://www.gnu.org/licenses/>.
 **********************************************************************/
package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockConstruction;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.rmi.RemoteException;
import java.sql.Date;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;
import com.itextpdf.text.pdf.parser.SimpleTextExtractionStrategy;
import com.itextpdf.text.pdf.parser.TextRenderInfo;
import com.itextpdf.text.pdf.parser.Vector;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.JVereinPlugin;
import de.jost_net.JVerein.Variable.AllgemeineMap;
import de.jost_net.JVerein.io.Exporter.ExportOptionen;
import de.jost_net.JVerein.keys.Beitragsmodel;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.JVereinDBService;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Vorlage;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.system.Application;
import de.willuhn.jameica.system.Settings;
import de.willuhn.util.ApplicationException;

class AuswertungGeburtstagslistePDFTest
{
  private static final int TEST_YEAR = 2026;

  @TempDir
  Path directory;

  @BeforeAll
  static void initializeFilters()
  {
    try (MockedStatic<Einstellungen> settings = mockStatic(Einstellungen.class))
    {
      settings.when(() -> Einstellungen.getEinstellung(Property.BEITRAGSMODEL))
          .thenReturn(Beitragsmodel.GLEICHERTERMINFUERALLE.getKey());
      settings.when(() -> Einstellungen.getEinstellung(Property.ARBEITSEINSATZ))
          .thenReturn(false);
      settings.when(() -> Einstellungen.getEinstellung(Property.ANLAGENKONTEN))
          .thenReturn(false);
      settings.when(() -> Einstellungen.getEinstellung(Property.RUECKLAGENKONTEN))
          .thenReturn(false);
      settings.when(() -> Einstellungen
          .getEinstellung(Property.VERBINDLICHKEITEN_FORDERUNGEN))
          .thenReturn(false);
      Filter.values();
    }
  }

  @Test
  void offersPdfForMembersAndUsesReportTemplates()
  {
    AuswertungGeburtstagslistePDF exporter = new AuswertungGeburtstagslistePDF();
    IOFormat[] formats = exporter.getIOFormats(Mitglied.class);
    assertEquals(1, formats.length);
    assertEquals("Geburtstagsliste PDF", formats[0].getName());
    assertArrayEquals(new String[] { "*.pdf" },
        formats[0].getFileExtensions());
    assertNull(exporter.getIOFormats(String.class));
    assertNull(exporter.getIOFormats(Mitglied.class,
        ExportOptionen.IS_NICHTMITGLIEDER));
    assertArrayEquals(new Filter[] { Filter.JUBELJAHR },
        exporter.getAusgabeParameter());

    Map<Filter, String> templateContext = Map.of(Filter.JUBELJAHR, "2032");
    Object[] members = new Object[0];
    try (MockedStatic<VorlageUtil> templates = mockStatic(VorlageUtil.class))
    {
      exporter.getTitle(templateContext, members, null);
      exporter.getSubtitle(templateContext, members, null);
      exporter.getDateiname(templateContext, members, null);
      templates.verify(() -> VorlageUtil.getName(
          VorlageTyp.AUSWERTUNG_GEBURTSTAGSLISTE_TITEL, templateContext));
      templates.verify(() -> VorlageUtil.getName(
          VorlageTyp.AUSWERTUNG_GEBURTSTAGSLISTE_SUBTITEL, templateContext));
      templates.verify(() -> VorlageUtil.getName(
          VorlageTyp.AUSWERTUNG_GEBURTSTAGSLISTE_DATEINAME, templateContext));
    }
  }

  @Test
  void resolvesSelectedYearInFilenameTitleSubtitleAndPdf() throws Exception
  {
    int selectedYear = 2032;
    Map<Filter, String> filter = Map.of(Filter.JUBELJAHR,
        Integer.toString(selectedYear));
    Object[] members = new Object[0];
    String title;
    try (MockedStatic<Einstellungen> settings = mockStatic(Einstellungen.class);
        MockedConstruction<Settings> jameicaSettings = mockConstruction(
            Settings.class);
        MockedConstruction<AllgemeineMap> generalMaps = mockConstruction(
            AllgemeineMap.class, (map, context) -> when(map.getMap(null))
                .thenAnswer(invocation -> new HashMap<>(Map.of(
                    "aktuellesdatum", "20261202", "aktuellezeit", "060500")))))
    {
      JVereinDBService db = mock(JVereinDBService.class);
      @SuppressWarnings("unchecked")
      DBIterator<Vorlage> vorlagen = mock(DBIterator.class);
      when(db.<Vorlage>createList(Vorlage.class)).thenReturn(vorlagen);
      settings.when(Einstellungen::getDBService).thenReturn(db);
      AuswertungGeburtstagslistePDF exporter = new AuswertungGeburtstagslistePDF();
      title = exporter.getTitle(filter, members, null);
      assertEquals("Geburtstagsliste 2032", title);
      assertEquals("Geburtstagsliste-2032-20261202-060500.pdf",
          exporter.getDateiname(filter, members, null));

      Vorlage customSubtitle = mock(Vorlage.class);
      when(customSubtitle.getMuster()).thenReturn("Auswertung $filter_jahr");
      when(vorlagen.hasNext()).thenReturn(true);
      when(vorlagen.next()).thenReturn(customSubtitle);
      assertEquals("Auswertung 2032", exporter.getSubtitle(filter, members, null));
    }

    String text = export(List.of(), selectedYear, title);
    assertTrue(text.indexOf(title) >= 0);
    assertTrue(text.indexOf(title, text.indexOf(title) + title.length()) >= 0);
    assertFalse(text.contains("$filter_jahr"));
  }

  @Test
  void rejectsMissingOrInvalidYear()
  {
    AuswertungGeburtstagslistePDF exporter = new AuswertungGeburtstagslistePDF();
    assertThrows(ApplicationException.class, () -> exporter.doExport(
        new Object[0], Map.of(), null, null, null));
    assertThrows(ApplicationException.class, () -> exporter.doExport(
        new Object[0], Map.of(Filter.JUBELJAHR, "invalid"), null, null, null));
  }

  @Test
  void usesTheSelectedYearAndOrdersMembersByBirthday() throws Exception
  {
    String text = export(List.of(
        member("1984-03-25", "Gerd", "Müller"),
        member("1960-03-30", "Anna", "Ende"),
        member("2010-03-02", "Ben", "Anfang"),
        member("1990-01-01", "Ute", "Neujahr")), TEST_YEAR);

    assertTrue(text.contains("25.3.1984"));
    assertTrue(text.matches("(?s).*Müller\\s*\\(42\\).*"));
    assertBefore(text, "Ute Neujahr", "Ben Anfang", "Gerd Müller",
        "Anna Ende");
  }

  @Test
  void omitsMembersWithoutBirthdaysAndReportsTheirCount() throws Exception
  {
    String text = export(List.of(member(null, "Ohne", "Datum")), TEST_YEAR);

    assertFalse(text.contains("Ohne Datum"));
    assertTrue(text.matches("(?s).*Geburtsdatum.*1.*"));
  }

  @Test
  void laysOutBirthdaysDownEachColumnBeforeMovingRight() throws Exception
  {
    List<Mitglied> members = new ArrayList<>();
    for (int day = 1; day <= 6; day++)
    {
      members.add(member(String.format("1984-03-%02d", day), "Person",
          "Nummer" + day));
    }
    export(members, TEST_YEAR);

    Map<String, Vector> positions = new HashMap<>();
    PdfReader reader = new PdfReader(Files.readAllBytes(
        directory.resolve("geburtstage.pdf")));
    try
    {
      for (int page = 1; page <= reader.getNumberOfPages(); page++)
      {
        PdfTextExtractor.getTextFromPage(reader, page,
            new SimpleTextExtractionStrategy()
            {
              @Override
              public void renderText(TextRenderInfo info)
              {
                for (int day = 1; day <= 6; day++)
                {
                  String name = "Nummer" + day;
                  if (info.getText().contains(name))
                  {
                    positions.put(name, info.getBaseline().getStartPoint());
                  }
                }
                super.renderText(info);
              }
            });
      }
    }
    finally
    {
      reader.close();
    }

    assertEquals(6, positions.size());
    for (int column = 0; column < 3; column++)
    {
      Vector top = positions.get("Nummer" + (column * 2 + 1));
      Vector bottom = positions.get("Nummer" + (column * 2 + 2));
      assertEquals(top.get(Vector.I1), bottom.get(Vector.I1), 0.1f);
      assertTrue(top.get(Vector.I2) > bottom.get(Vector.I2));
      if (column > 0)
      {
        assertTrue(top.get(Vector.I1) > positions
            .get("Nummer" + (column * 2 - 1)).get(Vector.I1));
      }
    }
  }

  @Test
  void usesConfiguredTableColors() throws Exception
  {
    export(List.of(member("1984-03-25", "Gerd", "Müller")), TEST_YEAR);
    PdfReader reader = new PdfReader(Files.readAllBytes(
        directory.resolve("geburtstage.pdf")));
    try
    {
      StringBuilder content = new StringBuilder();
      for (int page = 1; page <= reader.getNumberOfPages(); page++)
      {
        content.append(new String(reader.getPageContent(page),
            StandardCharsets.ISO_8859_1));
      }
      assertTrue(content.toString().contains("1 0 0 rg"));
      assertTrue(content.toString().contains("0 0 1 rg"));
    }
    finally
    {
      reader.close();
    }
  }

  @Test
  void monthHeadersSpanAllThreeColumns() throws Exception
  {
    export(List.of(member("1984-03-25", "Gerd", "Müller")), TEST_YEAR);
    PdfReader reader = new PdfReader(Files.readAllBytes(
        directory.resolve("geburtstage.pdf")));
    try
    {
      Pattern headerBackground = Pattern.compile(
          "1 0 0 rg\\s+([-\\d.]+) ([-\\d.]+) ([-\\d.]+) ([-\\d.]+) re\\s+f");
      int headers = 0;
      for (int page = 1; page <= reader.getNumberOfPages(); page++)
      {
        String content = new String(reader.getPageContent(page),
            StandardCharsets.ISO_8859_1);
        Matcher matcher = headerBackground.matcher(content);
        while (matcher.find())
        {
          headers++;
          assertEquals(30f, Float.parseFloat(matcher.group(1)), 0.1f);
          assertEquals(reader.getPageSize(page).getWidth() - 60f,
              Float.parseFloat(matcher.group(3)), 0.1f);
        }
      }
      assertEquals(12, headers);
    }
    finally
    {
      reader.close();
    }
  }

  @Test
  void movesMonthToNextPageWhenItFitsThere() throws Exception
  {
    List<Mitglied> members = new ArrayList<>();
    for (int i = 0; i < 120; i++)
    {
      members.add(member("1984-10-25", "Oktober", "Person" + i));
    }
    export(members, TEST_YEAR);

    PdfReader reader = new PdfReader(Files.readAllBytes(
        directory.resolve("geburtstage.pdf")));
    try
    {
      int septemberPage = -1;
      int octoberPage = -1;
      int pagesWithOctoberMembers = 0;
      for (int page = 1; page <= reader.getNumberOfPages(); page++)
      {
        String text = PdfTextExtractor.getTextFromPage(reader, page);
        if (text.contains("September"))
        {
          septemberPage = page;
        }
        if (text.contains("Oktober Person"))
        {
          pagesWithOctoberMembers++;
          octoberPage = page;
          assertTrue(text.contains("Oktober"));
        }
      }
      assertTrue(septemberPage > 0);
      assertEquals(1, pagesWithOctoberMembers);
      assertTrue(octoberPage > septemberPage);
    }
    finally
    {
      reader.close();
    }
  }

  @Test
  void preservesMembersAcrossPageBreaks() throws Exception
  {
    List<Mitglied> members = new ArrayList<>();
    for (int i = 0; i < 300; i++)
    {
      members.add(member("1984-03-25", "Mitglied", "Nummer" + i));
    }

    String text = export(members, TEST_YEAR);
    assertTrue(pageCount > 1);
    for (int i = 0; i < members.size(); i++)
    {
      assertTrue(text.contains("Nummer" + i));
    }
    PdfReader reader = new PdfReader(Files.readAllBytes(
        directory.resolve("geburtstage.pdf")));
    try
    {
      int pagesWithBirthdays = 0;
      for (int page = 1; page <= reader.getNumberOfPages(); page++)
      {
        String pageText = PdfTextExtractor.getTextFromPage(reader, page);
        if (pageText.contains("Mitglied Nummer"))
        {
          pagesWithBirthdays++;
          assertTrue(pageText.contains("März"),
              "Monatsüberschrift fehlt auf Seite " + page);
        }
      }
      assertTrue(pagesWithBirthdays > 1);
    }
    finally
    {
      reader.close();
    }
  }

  private int pageCount;

  private Mitglied member(String birthday, String firstName, String lastName)
      throws RemoteException
  {
    Mitglied member = mock(Mitglied.class);
    when(member.getGeburtsdatum())
        .thenReturn(birthday == null ? Einstellungen.NODATE : Date.valueOf(birthday));
    when(member.getPersonenart()).thenReturn("n");
    when(member.getVorname()).thenReturn(firstName);
    when(member.getName()).thenReturn(lastName);
    return member;
  }

  private String export(List<Mitglied> members, int year) throws Exception
  {
    return export(members, year, "");
  }

  private String export(List<Mitglied> members, int year, String title)
      throws Exception
  {
    ExportLayoutParam params = new ExportLayoutParam();
    params.setLinks(30);
    params.setRechts(30);
    params.setOben(30);
    params.setUnten(30);
    params.setQuerformat(false);
    params.setFontHeader(Reporter.getFreeSans(12, BaseColor.BLACK));
    params.setFontNormal(Reporter.getFreeSans(10, BaseColor.BLACK));
    params.setColorHeader(BaseColor.RED);
    params.setColorTable(BaseColor.BLUE);
    params.setTitle(title);
    File file = directory.resolve("geburtstage.pdf").toFile();
    Object[] objects = members.toArray();
    try (MockedStatic<Application> application = mockStatic(Application.class,
        RETURNS_DEEP_STUBS);
        MockedStatic<Einstellungen> settings = mockStatic(Einstellungen.class))
    {
      var pluginLoader = Application.getPluginLoader();
      doReturn(mock(JVereinPlugin.class, RETURNS_DEEP_STUBS))
          .when(pluginLoader).getPlugin(JVereinPlugin.class);
      settings.when(() -> Einstellungen
          .getEinstellung(Property.TABELLEN_HEADER_TRANSPARENT))
          .thenReturn(false);
      settings.when(() -> Einstellungen
          .getEinstellung(Property.TABELLEN_ZELLEN_TRANSPARENT))
          .thenReturn(false);
      AuswertungGeburtstagslistePDF exporter = new AuswertungGeburtstagslistePDF();
      exporter.doExport(objects, Map.of(Filter.JUBELJAHR, Integer.toString(year)),
          file, params, null);
    }
    PdfReader reader = new PdfReader(Files.readAllBytes(file.toPath()));
    try
    {
      pageCount = reader.getNumberOfPages();
      StringBuilder text = new StringBuilder();
      for (int page = 1; page <= pageCount; page++)
      {
        text.append(PdfTextExtractor.getTextFromPage(reader, page)).append('\n');
      }
      return text.toString();
    }
    finally
    {
      reader.close();
    }
  }

  private void assertBefore(String text, String... entries)
  {
    int previous = -1;
    for (String entry : entries)
    {
      int index = text.indexOf(entry);
      assertTrue(index > previous, "Fehlt oder falsch sortiert: " + entry);
      previous = index;
    }
  }
}
