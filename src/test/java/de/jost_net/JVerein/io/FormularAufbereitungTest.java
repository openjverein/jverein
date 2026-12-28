package de.jost_net.JVerein.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.text.pdf.parser.ImageRenderInfo;
import com.itextpdf.text.pdf.parser.Matrix;
import com.itextpdf.text.pdf.parser.PdfReaderContentParser;
import com.itextpdf.text.pdf.parser.PdfTextExtractor;
import com.itextpdf.text.pdf.parser.RenderListener;
import com.itextpdf.text.pdf.parser.TextRenderInfo;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.Variable.RechnungVar;
import de.jost_net.JVerein.keys.Ausrichtung;
import de.jost_net.JVerein.keys.Fonts;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Formular;
import de.jost_net.JVerein.rmi.Formularfeld;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Rechnung;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.redsix.pdfcompare.PdfComparator;
import de.willuhn.datasource.pseudo.PseudoIterator;
import de.willuhn.util.ApplicationException;

public class FormularAufbereitungTest
{

  private static MockedStatic<Einstellungen> einstellungen;

  @BeforeAll
  static void init()
  {
    einstellungen = Mockito.mockStatic(Einstellungen.class);

    einstellungen.when(() -> Einstellungen.getEinstellung(Property.NAME))
        .thenReturn("Testverein");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.STRASSE))
        .thenReturn("Testweg");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.PLZ))
        .thenReturn("10000");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.ORT))
        .thenReturn("Testhausen");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.STAAT))
        .thenReturn("DE");
    einstellungen
        .when(() -> Einstellungen.getEinstellung(Property.STEUERNUMMER))
        .thenReturn("01/001/001");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.USTID))
        .thenReturn("DE121212121");
    einstellungen
        .when(() -> Einstellungen.getEinstellung(Property.GLAEUBIGERID))
        .thenReturn("DE00000000");
    einstellungen
        .when(
            () -> Einstellungen.getEinstellung(Property.EXTERNEMITGLIEDSNUMMER))
        .thenReturn(false);
  }

  @AfterAll
  static void cleanup()
  {
    einstellungen.close();
  }

  @Test
  @DisplayName("Formularaufbereitng und ZUGFeRD Rechnung testen")
  void formularTest()
      throws ApplicationException, IOException, DocumentException
  {
    Formularfeld formularfeld = mock(Formularfeld.class);
    doReturn("test").when(formularfeld).getName();
    doReturn(Fonts.FreeSans.getName()).when(formularfeld).getFont();
    doReturn(20d).when(formularfeld).getX();
    doReturn(120d).when(formularfeld).getY();
    doReturn(Ausrichtung.LINKS).when(formularfeld).getAusrichtung();
    doReturn(8).when(formularfeld).getFontsize();

    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    Document doc = new Document();
    PdfWriter writer = PdfWriter.getInstance(doc, bos);
    doc.open();
    doc.newPage();
    doc.add(new Paragraph("Formulartest"));
    doc.close();
    writer.close();

    Formular formular = mock(Formular.class);
    doReturn(1).when(formular).getZaehler();
    doReturn(bos.toByteArray()).when(formular).getInhalt();
    doReturn(PseudoIterator.fromArray(new Formularfeld[] { formularfeld }))
        .when(formular).getFormularfelder(1);

    Sollbuchung sollbuchung = mock(Sollbuchung.class);
    doReturn(new Date()).when(sollbuchung).getDatum();

    SollbuchungPosition sbp = mock(SollbuchungPosition.class);
    doReturn(new BigDecimal("100.00")).when(sbp).getNettobetrag();
    doReturn("Mitgliedsbeitrag").when(sbp).getZweck();
    doReturn(new BigDecimal("7.00")).when(sbp).getSteuersatz();

    Mitglied mitglied = mock(Mitglied.class);
    doReturn("0100").when(mitglied).getTelefonprivat();
    doReturn("test@test.de").when(mitglied).getEmail();

    Rechnung rechnung = mock(Rechnung.class);
    doReturn(Arrays.asList(sollbuchung)).when(rechnung).getSollbuchungList();
    doReturn(new Date()).when(rechnung).getDatum();
    doReturn("111").when(rechnung).getID();
    doReturn(new Zahlungsweg(Zahlungsweg.BASISLASTSCHRIFT)).when(rechnung)
        .getZahlungsweg();
    doReturn("DE00").when(rechnung).getIBAN();
    doReturn("1111").when(rechnung).getMandatID();
    doReturn(mitglied).when(rechnung).getMitglied();
    doReturn("Hans").when(rechnung).getVorname();
    doReturn("Meier").when(rechnung).getName();
    doReturn("Testweg").when(rechnung).getStrasse();
    doReturn("10000").when(rechnung).getPlz();
    doReturn("Testhausen").when(rechnung).getOrt();
    doReturn("").when(rechnung).getAdressierungszusatz();
    doReturn(Arrays.asList(sbp)).when(rechnung).getSollbuchungPositionList();
    doReturn(new BigDecimal("107.00")).when(rechnung).getBetrag();

    File file = File.createTempFile("formular", ".pdf");

    FormularAufbereitung aufbereitung = new FormularAufbereitung(file, true,
        false);
    aufbereitung.writeForm(formular, Collections.singletonMap("test", "Test"));
    aufbereitung.closeFormular();

    aufbereitung.addZUGFeRD(rechnung, false);

    file.deleteOnExit();
  }

  @Test
  @DisplayName("Entwurf-Hinweis nur in der Formularvorschau anzeigen")
  void entwurfHinweisNurInVorschau()
      throws ApplicationException, IOException, DocumentException
  {
    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    Document doc = new Document();
    PdfWriter writer = PdfWriter.getInstance(doc, bos);
    doc.open();
    doc.add(new Paragraph("Formulartest"));
    doc.close();
    writer.close();

    Formular formular = mock(Formular.class);
    doReturn(1).when(formular).getZaehler();
    doReturn(bos.toByteArray()).when(formular).getInhalt();
    doReturn(PseudoIterator.fromArray(new Formularfeld[0])).when(formular).getFormularfelder(1);

    for (boolean entwurf : new boolean[] { true, false })
    {
      File file = File.createTempFile("formular-entwurf", ".pdf");
      FormularAufbereitung aufbereitung = new FormularAufbereitung(file, false, false);
      aufbereitung.writeForm(formular, Collections.emptyMap(), entwurf);
      aufbereitung.closeFormular();

      PdfReader reader = new PdfReader(Files.readAllBytes(file.toPath()));
      String text = PdfTextExtractor.getTextFromPage(reader, 1);
      reader.close();

      assertEquals(entwurf, text.contains("ENTWURF"));
      file.deleteOnExit();
    }
  }

  @Test
  @DisplayName("Bildfelder werden als Bild gerendert und mit Schriftgröße skaliert")
  void bildfeldWirdAlsBildMitSchriftgroesseSkaliert()
      throws Exception
  {
    Formularfeld feld = mock(Formularfeld.class);
    doReturn("signature").when(feld).getName();
    doReturn(Fonts.FreeSans.getName()).when(feld).getFont();
    doReturn(20d).when(feld).getX();
    doReturn(200d).when(feld).getY();
    doReturn(Ausrichtung.LINKS).when(feld).getAusrichtung();
    doReturn(5).when(feld).getFontsize();

    ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
    ImageIO.write(new BufferedImage(100, 80, BufferedImage.TYPE_INT_RGB), "png", imageBytes);

    ByteArrayOutputStream formBytes = new ByteArrayOutputStream();
    Document source = new Document();
    PdfWriter sourceWriter = PdfWriter.getInstance(source, formBytes);
    source.open();
    source.newPage();
    source.add(new Paragraph(" "));
    source.close();
    sourceWriter.close();

    Formular formular = mock(Formular.class);
    doReturn(1).when(formular).getZaehler();
    doReturn(formBytes.toByteArray()).when(formular).getInhalt();
    doReturn(PseudoIterator.fromArray(new Formularfeld[] { feld })).when(formular).getFormularfelder(1);

    File file = File.createTempFile("formular-bildfeld", ".pdf");
    FormularAufbereitung aufbereitung = new FormularAufbereitung(file, false, false);
    aufbereitung.writeForm(formular, Collections.singletonMap("signature", com.itextpdf.text.Image.getInstance(imageBytes.toByteArray())));
    aufbereitung.closeFormular();

    PdfReader reader = new PdfReader(Files.readAllBytes(file.toPath()));
    assertTrue(PdfTextExtractor.getTextFromPage(reader, 1).indexOf("Rectangle:") < 0);
    float[] imageDimensions = { 0, 0 };
    new PdfReaderContentParser(reader).processContent(1, new RenderListener()
    {
      @Override
      public void beginTextBlock()
      {
      }

      @Override
      public void renderText(TextRenderInfo renderInfo)
      {
      }

      @Override
      public void endTextBlock()
      {
      }

      @Override
      public void renderImage(ImageRenderInfo renderInfo)
      {
        Matrix matrix = renderInfo.getImageCTM();
        imageDimensions[0] = matrix.get(Matrix.I11);
        imageDimensions[1] = matrix.get(Matrix.I22);
      }
    });
    reader.close();

    assertEquals(50, imageDimensions[0], 0.01);
    assertEquals(40, imageDimensions[1], 0.01);
    file.deleteOnExit();
  }

  @Test
  @DisplayName("QR-Code wird mit Schriftgröße skaliert und ausgerichtet")
  void qrCodeWirdMitSchriftgroesseSkaliert() throws Exception
  {
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.ZAEHLERLAENGE)).thenReturn(5);
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.QRCODESIZEINMM)).thenReturn(20);
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.QRCODETEXTVELOCITY)).thenReturn("Beitrag");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.IBAN)).thenReturn("DE02120300000000202051");
    einstellungen.when(() -> Einstellungen.getEinstellung(Property.BIC)).thenReturn("BYLADEM1001");

    ByteArrayOutputStream formBytes = new ByteArrayOutputStream();
    Document source = new Document();
    PdfWriter.getInstance(source, formBytes);
    source.open();
    source.add(new Paragraph(" "));
    source.close();

    Formularfeld feld = mock(Formularfeld.class);
    doReturn("$" + RechnungVar.QRCODE_SUMME.getName()).when(feld).getName();
    doReturn(Fonts.FreeSans.getName()).when(feld).getFont();
    doReturn(100d).when(feld).getX();
    doReturn(200d).when(feld).getY();
    Formular formular = mock(Formular.class);
    doReturn(1).when(formular).getZaehler();
    doReturn(formBytes.toByteArray()).when(formular).getInhalt();
    Mockito.doAnswer(invocation -> PseudoIterator.fromArray(new Formularfeld[] { feld }))
        .when(formular).getFormularfelder(1);

    int[] schriftgroessen = { 5, 10, 20 };
    Ausrichtung[] ausrichtungen = { Ausrichtung.LINKS, Ausrichtung.MITTE, Ausrichtung.RECHTS };
    for (int n = 0; n < schriftgroessen.length; n++)
    {
      doReturn(schriftgroessen[n]).when(feld).getFontsize();
      doReturn(ausrichtungen[n]).when(feld).getAusrichtung();
      Map<String, Object> map = new HashMap<>();
      map.put(RechnungVar.QRCODE_SUMME_OFFEN.getName(), new BigDecimal("10.00"));
      map.put(RechnungVar.ZAHLUNGSWEG.getName(), Zahlungsweg.ÜBERWEISUNG);

      File file = File.createTempFile("formular-qrcode", ".pdf");
      try
      {
        FormularAufbereitung aufbereitung = new FormularAufbereitung(file, false, false);
        aufbereitung.writeForm(formular, map);
        aufbereitung.closeFormular();

        PdfReader reader = new PdfReader(Files.readAllBytes(file.toPath()));
        float[] matrixValues = new float[4];
        new PdfReaderContentParser(reader).processContent(1, new RenderListener()
        {
          @Override
          public void beginTextBlock() { }

          @Override
          public void renderText(TextRenderInfo renderInfo) { }

          @Override
          public void endTextBlock() { }

          @Override
          public void renderImage(ImageRenderInfo renderInfo)
          {
            Matrix matrix = renderInfo.getImageCTM();
            matrixValues[0] = matrix.get(Matrix.I11);
            matrixValues[1] = matrix.get(Matrix.I22);
            matrixValues[2] = matrix.get(Matrix.I31);
            matrixValues[3] = matrix.get(Matrix.I32);
          }
        });
        reader.close();

        float size = 20 / 0.3514598f * schriftgroessen[n] / 10;
        assertEquals(size, matrixValues[0], 0.01);
        assertEquals(size, matrixValues[1], 0.01);
        assertEquals(100 / 0.3514598f - size * n / 2, matrixValues[2], 0.01);
        assertEquals(200 / 0.3514598f - size, matrixValues[3], 0.01);
      }
      finally
      {
        Files.deleteIfExists(file.toPath());
      }
    }
  }

  @Test
  @DisplayName("Html in Formular testen")
  void formularHtmlTest() throws ApplicationException, IOException,
      DocumentException, URISyntaxException
  {
    Formularfeld feld1 = mock(Formularfeld.class);
    doReturn(
        "<table border='1'><tr><td>Spalte</td><td><b>Fett</b></td><td><i>Kursiv</i></td></tr>"
            + "<tr><td><strong>Strong</strong></td><td><small>Klein</small></td><td><s>Durchgestrichen</s></td></tr></table>"
            + "<ul style='list-style-type:\"-\"'><li>Aufzählung</li><li>mit mehreren</li><li>Punkten</li></ul>"
            + "<p>Text mit Sonderzeichen aus Velocity $test_feld</p>")
                .when(feld1).getName();
    doReturn(Fonts.FreeSans.getName()).when(feld1).getFont();
    doReturn(30d).when(feld1).getX();
    doReturn(260d).when(feld1).getY();
    doReturn(Ausrichtung.LINKS).when(feld1).getAusrichtung();
    doReturn(10).when(feld1).getFontsize();

    Formularfeld feld2 = mock(Formularfeld.class);
    doReturn(
        "<p>Feld mit ungültiger Font,<br /> Fallback soll verwendet werden</p>")
            .when(feld2).getName();
    doReturn("font-gibt-es-nicht").when(feld2).getFont();
    doReturn(170d).when(feld2).getX();
    doReturn(180d).when(feld2).getY();
    doReturn(Ausrichtung.RECHTS).when(feld2).getAusrichtung();
    doReturn(15).when(feld2).getFontsize();

    Formularfeld feld3 = mock(Formularfeld.class);
    doReturn("<p>Feld über mehrere Seiten.</p>"
        + "<div style='width:60px'><p>Das ist ein langer Text, die Breite ist per CSS festgelegt.</p></div>[[nEwPage]]"
        + "<p>Das steht auf der 2. Seite an der gleichen Position wie auf der 1. Seite.</p>")
            .when(feld3).getName();
    doReturn(Fonts.CourierPrime.getName()).when(feld3).getFont();
    doReturn(40d).when(feld3).getX();
    doReturn(220d).when(feld3).getY();
    doReturn(Ausrichtung.MITTE).when(feld3).getAusrichtung();
    doReturn(12).when(feld3).getFontsize();

    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    Document doc = new Document();
    PdfWriter writer = PdfWriter.getInstance(doc, bos);
    doc.open();
    doc.newPage();
    doc.add(new Paragraph("Formulartest"));
    doc.close();
    writer.close();

    Formular formular = mock(Formular.class);
    doReturn(1).when(formular).getZaehler();
    doReturn(bos.toByteArray()).when(formular).getInhalt();
    doReturn(
        PseudoIterator.fromArray(new Formularfeld[] { feld1, feld2, feld3 }))
            .when(formular).getFormularfelder(1);

    File file = File.createTempFile("formular", ".pdf");

    FormularAufbereitung aufbereitung = new FormularAufbereitung(file, true,
        false);
    aufbereitung.writeForm(formular,
        Collections.singletonMap("test_feld", "(&,<,>,→,…,~,€,ł)"));
    aufbereitung.closeFormular();

    // Erstelltes PDF mit Soll-PDF vergleichen
    File soll = new File(getClass().getClassLoader()
        .getResource("formular-test-html.pdf").toURI());
    assertTrue(new PdfComparator<>(soll, file).compare().isEqual(),
        "Das PDF das aus einem HTML-Formular generiert wurde, sieht nicht wie erwartet aus.");

    file.deleteOnExit();
  }

  @Test
  @DisplayName("Ungültiges XHtml in Formular testen")
  void formularUngueltigesHtmlTest()
      throws ApplicationException, IOException, DocumentException
  {
    Formularfeld formularfeld = mock(Formularfeld.class);
    doReturn("<p>Test<div></p>").when(formularfeld).getName();
    doReturn(Fonts.FreeSans.getName()).when(formularfeld).getFont();
    doReturn(30d).when(formularfeld).getX();
    doReturn(260d).when(formularfeld).getY();
    doReturn(Ausrichtung.LINKS).when(formularfeld).getAusrichtung();
    doReturn(10).when(formularfeld).getFontsize();

    ByteArrayOutputStream bos = new ByteArrayOutputStream();
    Document doc = new Document();
    PdfWriter writer = PdfWriter.getInstance(doc, bos);
    doc.open();
    doc.newPage();
    doc.add(new Paragraph("Formulartest"));
    doc.close();
    writer.close();

    Formular formular = mock(Formular.class);
    doReturn(1).when(formular).getZaehler();
    doReturn(bos.toByteArray()).when(formular).getInhalt();
    doReturn(PseudoIterator.fromArray(new Formularfeld[] { formularfeld }))
        .when(formular).getFormularfelder(1);

    File file = File.createTempFile("formular", ".pdf");

    FormularAufbereitung aufbereitung = new FormularAufbereitung(file, false,
        false);
    assertThrows(ApplicationException.class, () -> aufbereitung
        .writeForm(formular, Collections.singletonMap("test", "Test")));

    aufbereitung.closeFormular();

    file.deleteOnExit();
  }
}
