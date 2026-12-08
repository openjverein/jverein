package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Date;
import java.util.concurrent.atomic.AtomicBoolean;
import java.awt.image.BufferedImage;
import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.pdf.PdfDictionary;
import com.itextpdf.text.pdf.PdfName;
import com.itextpdf.text.pdf.PdfObject;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.JVereinPlugin;
import de.jost_net.JVerein.rmi.Beleg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Buchungsklasse;
import de.jost_net.JVerein.rmi.Konto;
import de.jost_net.JVerein.rmi.Steuer;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.plugin.Manifest;
import de.willuhn.jameica.plugin.PluginLoader;
import de.willuhn.jameica.system.Application;
import de.willuhn.util.ProgressMonitor;

class BelegBuchungExportTest
{
  @TempDir
  Path tempDir;

  private final AtomicBoolean steuerInBuchung = new AtomicBoolean();

  private final AtomicBoolean klasseInBuchung = new AtomicBoolean();

  private MockedStatic<Einstellungen> einstellungen;

  private MockedStatic<Application> application;

  @BeforeEach
  void setUp() throws Exception
  {
    steuerInBuchung.set(false);
    klasseInBuchung.set(false);

    einstellungen = Mockito.mockStatic(Einstellungen.class);
    application = Mockito.mockStatic(Application.class);

    einstellungen
        .when(() -> Einstellungen.getEinstellung(Property.NAME))
        .thenReturn("Testverein");
    einstellungen
        .when(() -> Einstellungen
            .getEinstellung(Property.TABELLEN_HEADER_TRANSPARENT))
        .thenReturn(false);
    einstellungen
        .when(() -> Einstellungen
            .getEinstellung(Property.TABELLEN_ZELLEN_TRANSPARENT))
        .thenReturn(false);
    einstellungen
        .when(() -> Einstellungen.getEinstellung(Property.STEUERINBUCHUNG))
        .thenAnswer(invocation -> steuerInBuchung.get());
    einstellungen
        .when(() -> Einstellungen
            .getEinstellung(Property.BUCHUNGSKLASSEINBUCHUNG))
        .thenAnswer(invocation -> klasseInBuchung.get());

    PluginLoader pluginLoader = mock(PluginLoader.class);
    JVereinPlugin plugin = mock(JVereinPlugin.class);
    Manifest manifest = new Manifest(new File("plugin.xml").getAbsoluteFile());
    doReturn(manifest).when(plugin).getManifest();
    when(pluginLoader.getPlugin(JVereinPlugin.class)).thenReturn(plugin);
    application.when(Application::getPluginLoader).thenReturn(pluginLoader);
  }

  @AfterEach
  void tearDown()
  {
    application.close();
    einstellungen.close();
  }

  @Test
  void zeigtSteuerUndBuchungsklasseNurBeiAktivierterEinstellung()
      throws Exception
  {
    for (boolean steuerAktiv : new boolean[] { false, true })
    {
      steuerInBuchung.set(steuerAktiv);
      for (boolean klasseAktiv : new boolean[] { false, true })
      {
        klasseInBuchung.set(klasseAktiv);

        Buchung buchung = createBuchung();
        Path pdfFile = tempDir.resolve(
            "export-" + steuerAktiv + "-" + klasseAktiv + ".pdf");

        new BelegBuchungExport().doExport(new Object[] { buchung }, null,
            pdfFile.toFile(), createLayout(), mock(ProgressMonitor.class));

        String text = extractText(pdfFile);
        String steuersatz = Einstellungen.BIGDECIMALFORMAT
            .format(new BigDecimal("73.41")) + " %";
        String normalizedText = text.replaceAll("-\\s+", "")
            .replaceAll("\\s+", "");

        assertEquals(steuerAktiv, normalizedText.contains("Steuersatz"));
        assertEquals(steuerAktiv,
            normalizedText.contains(steuersatz.replaceAll("\\s+", "")), text);
        assertEquals(klasseAktiv, normalizedText.contains("Buchungsklasse"));
        assertEquals(klasseAktiv, normalizedText.contains("Testklasse"));

        if (steuerAktiv)
        {
          verify(buchung, atLeastOnce()).getSteuer();
        }
        else
        {
          verify(buchung, never()).getSteuer();
        }

        if (klasseAktiv)
        {
          verify(buchung, atLeastOnce()).getBuchungsklasse();
        }
        else
        {
          verify(buchung, never()).getBuchungsklasse();
        }
      }
    }
  }

  @Test
  void erkenntPdfBeiAbweichenderDateiendung() throws Exception
  {
    Path belegDatei = tempDir.resolve("beleg.txt");
    createPdf(belegDatei, "PDF-Belegtext");

    Path exportDatei = tempDir.resolve("export.pdf");
    export(createBuchung(belegDatei.toFile()), exportDatei);

    assertTrue(extractText(exportDatei).contains("PDF-Belegtext"));
  }

  @Test
  void erkenntBilderBeiAbweichenderDateiendung() throws Exception
  {
    for (String format : new String[] { "png", "jpg" })
    {
      Path belegDatei = tempDir.resolve("beleg-" + format + ".txt");
      ImageIO.write(new BufferedImage(2, 2, BufferedImage.TYPE_INT_RGB), format,
          belegDatei.toFile());

      Path exportDatei = tempDir.resolve("export-" + format + ".pdf");
      export(createBuchung(belegDatei.toFile()), exportDatei);

      PdfReader reader = new PdfReader(exportDatei.toString());
      try
      {
        PdfDictionary resources = reader.getPageN(1)
            .getAsDict(PdfName.RESOURCES);
        PdfDictionary xobjects = resources.getAsDict(PdfName.XOBJECT);
        assertNotNull(xobjects);
        boolean hasImage = false;
        for (PdfName name : xobjects.getKeys())
        {
          PdfObject object = PdfReader.getPdfObject(xobjects.get(name));
          if (object instanceof PdfDictionary xobject
              && PdfName.IMAGE.equals(xobject.getAsName(PdfName.SUBTYPE)))
          {
            hasImage = true;
            break;
          }
        }
        assertTrue(hasImage);
      }
      finally
      {
        reader.close();
      }
    }
  }

  @SuppressWarnings("unchecked")
  private Buchung createBuchung() throws Exception
  {
    Path belegDatei = tempDir.resolve("beleg.txt");
    Files.writeString(belegDatei, "Belegtext");
    return createBuchung(belegDatei.toFile());
  }

  @SuppressWarnings("unchecked")
  private Buchung createBuchung(File belegDatei) throws Exception
  {
    Beleg beleg = mock(Beleg.class);
    doReturn("Beleg-1").when(beleg).getBelegnummer();
    doReturn(new Date()).when(beleg).getDatum();
    doReturn(belegDatei).when(beleg).getFile();

    Konto konto = mock(Konto.class);
    doReturn("1234").when(konto).getNummer();

    Buchungsart buchungsart = mock(Buchungsart.class);
    doReturn("Testbuchungsart").when(buchungsart).getBezeichnung();

    Steuer steuer = mock(Steuer.class);
    doReturn(new BigDecimal("73.41")).when(steuer).getSatz();

    Buchungsklasse buchungsklasse = mock(Buchungsklasse.class);
    doReturn("Testklasse").when(buchungsklasse).getBezeichnung();

    Buchung buchung = mock(Buchung.class);
    DBIterator<Beleg> belege = mock(DBIterator.class);
    doReturn(true, true, false).when(belege).hasNext();
    doReturn(beleg).when(belege).next();
    doReturn(belege).when(buchung).getBelegList();
    doReturn(konto).when(buchung).getKonto();
    doReturn(new BigDecimal("123.45")).when(buchung).getBetrag();
    doReturn(new Date()).when(buchung).getDatum();
    doReturn("Testzweck").when(buchung).getZweck();
    doReturn("Testname").when(buchung).getName();
    doReturn(buchungsart).when(buchung).getBuchungsart();
    doReturn(steuer).when(buchung).getSteuer();
    doReturn(buchungsklasse).when(buchung).getBuchungsklasse();
    return buchung;
  }

  private void export(Buchung buchung, Path pdfFile) throws Exception
  {
    new BelegBuchungExport().doExport(new Object[] { buchung }, null,
        pdfFile.toFile(), createLayout(), mock(ProgressMonitor.class));
  }

  private void createPdf(Path file, String text) throws Exception
  {
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    Document document = new Document();
    PdfWriter.getInstance(document, output);
    document.open();
    document.add(new Paragraph(text));
    document.close();
    Files.write(file, output.toByteArray());
  }

  private ExportLayoutParam createLayout()
  {
    ExportLayoutParam params = new ExportLayoutParam();
    params.setLinks(20);
    params.setRechts(20);
    params.setOben(20);
    params.setUnten(20);
    params.setColorHeader(BaseColor.LIGHT_GRAY);
    params.setColorTable(BaseColor.WHITE);
    params.setFontHeader(Reporter.getFreeSans(8));
    params.setFontNormal(Reporter.getFreeSans(8));
    params.setFontFett(Reporter.getFreeSansBold(8));
    return params;
  }

  private String extractText(Path pdfFile) throws Exception
  {
    PdfReader reader = new PdfReader(pdfFile.toString());
    try
    {
      return PdfTextExtractor.getTextFromPage(reader, 1);
    }
    finally
    {
      reader.close();
    }
  }
}
