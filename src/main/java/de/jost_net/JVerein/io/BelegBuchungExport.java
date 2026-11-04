package de.jost_net.JVerein.io;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.MalformedURLException;
import java.rmi.RemoteException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import com.itextpdf.text.BaseColor;
import com.itextpdf.text.Document;
import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import com.itextpdf.text.Font;
import com.itextpdf.text.Image;
import com.itextpdf.text.PageSize;
import com.itextpdf.text.Paragraph;
import com.itextpdf.text.Phrase;
import com.itextpdf.text.pdf.ColumnText;
import com.itextpdf.text.pdf.PdfContentByte;
import com.itextpdf.text.pdf.PdfPCell;
import com.itextpdf.text.pdf.PdfPTable;
import com.itextpdf.text.pdf.PdfImportedPage;
import com.itextpdf.text.pdf.PdfReader;
import com.itextpdf.text.pdf.PdfWriter;
import com.itextpdf.text.pdf.PdfPageEventHelper;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.control.BuchungsControl;
import de.jost_net.JVerein.gui.view.BuchungListeView;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Beleg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.BeanUtil;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.jameica.gui.GUI;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class BelegBuchungExport implements Exporter
{
  private static final float MARGIN = 30;

  private static final float HEADER_HEIGHT = 75;

  private static final float SPACING = 15;

  private static final String VEREINSNAME = "Vereinsname e. V.";

  private final List<PdfReader> pdfReaders = new ArrayList<>();

  private Beleg aktuellerBeleg;

  private Font kopfFont;

  private Font kopfRotFont;

  @Override
  public String getName()
  {
    return "Beleg mit aufgedrucken Buchungsdaten";
  }

  @Override
  public IOFormat[] getIOFormats(Class<?> objectType)
  {
    if (objectType != BuchungListeView.class)
      return null;

    IOFormat f = new IOFormat()
    {
      @Override
      public String getName()
      {
        return BelegBuchungExport.this.getName();
      }

      @Override
      public String[] getFileExtensions()
      {
        return new String[] { "*.pdf" };
      }
    };

    return new IOFormat[] { f };
  }

  @Override
  public void doExport(Object[] os, IOFormat format, File file,
      ExportLayoutParam params, ProgressMonitor monitor)
      throws ApplicationException, DocumentException, IOException
  {
    pdfReaders.clear();

    final Object[][] obs = new Object[1][];

    GUI.startSync(() -> {
      BuchungsControl control = (BuchungsControl) os[0];

      try
      {
        obs[0] = control.getTablePart().getItems().toArray();
      }
      catch (RemoteException | ApplicationException e)
      {
        e.printStackTrace();
      }
    });

    Object[] objects = obs[0];

    if (file.isDirectory())
      throw new ApplicationException("Das Exportziel ist ein Verzeichnis.");

    if (objects == null || objects.length == 0)
      throw new ApplicationException("Keine Buchungen vorhanden.");

    Map<Beleg, List<Buchung>> belegMap = new HashMap<>();

    for (Object o : objects)
    {
      if (o instanceof Buchung buchung)
      {
        DBIterator<Beleg> it = buchung.getBelegList();

        while (it.hasNext())
        {
          Beleg beleg = findBeleg(belegMap, it.next());

          belegMap.computeIfAbsent(beleg, k -> new ArrayList<>()).add(buchung);
        }
      }
    }

    if (belegMap.isEmpty())
      throw new ApplicationException(
          "Keine Belege zu den Buchungen vorhanden.");

    Document doc = new Document(PageSize.A4, MARGIN, MARGIN, HEADER_HEIGHT,
        MARGIN);

    PdfWriter writer = PdfWriter.getInstance(doc, new FileOutputStream(file));

    Font normalFont = new Font(params.getFontHeader().getFamily(), 8,
        Font.NORMAL, BaseColor.BLACK);

    Font smallFont = new Font(params.getFontHeader().getFamily(), 7,
        Font.NORMAL, BaseColor.BLACK);

    Font redFont = new Font(params.getFontHeader().getFamily(), 9, Font.BOLD,
        BaseColor.RED);

    Font titleFont = new Font(params.getFontHeader().getFamily(), 14, Font.BOLD,
        BaseColor.RED);

    kopfFont = normalFont;
    kopfRotFont = redFont;

    doc.open();

    int i = 0;

    for (Entry<Beleg, List<Buchung>> entry : belegMap.entrySet())
    {
      Beleg beleg = entry.getKey();
      List<Buchung> buchungen = entry.getValue();

      aktuellerBeleg = beleg;

      if (i > 0)
        doc.newPage();

      Paragraph verein = new Paragraph(VEREINSNAME, titleFont);

      verein.setAlignment(Element.ALIGN_CENTER);
      verein.setSpacingAfter(4);
      doc.add(verein);

      Paragraph titel = new Paragraph("BUCHUNGSNACHWEIS", redFont);

      titel.setAlignment(Element.ALIGN_CENTER);
      titel.setSpacingAfter(10);
      doc.add(titel);

      PdfPTable kopf = new PdfPTable(2);
      kopf.setWidthPercentage(100);
      kopf.setWidths(new float[] { 1, 1 });
      kopf.setSpacingAfter(10);

      kopf.addCell(createCell("Belegnummer: " + getBelegnummer(beleg),
          normalFont, Element.ALIGN_LEFT));

      kopf.addCell(createCell("Belegdatum: " + getBelegdatum(beleg), normalFont,
          Element.ALIGN_LEFT));

      doc.add(kopf);

      PdfPTable table = new PdfPTable(7);

      table.setWidthPercentage(100);

      table.setWidths(new float[] { 1.5f, 3.0f, 2.5f, 1.5f, 1.2f, 1.8f, 1.5f });

      table.setHeaderRows(1);
      table.setSplitRows(true);
      table.setSplitLate(false);

      String[] headers = { "Datum", "Text", "Name", "Betrag", "Steuersatz",
          "Steuerbetrag", "Konto" };

      for (String header : headers)
      {
        PdfPCell cell = createCell(header, redFont, Element.ALIGN_CENTER);

        cell.setBackgroundColor(new BaseColor(245, 245, 245));

        table.addCell(cell);
      }

      BigDecimal summeBetrag = BigDecimal.ZERO;
      BigDecimal summeSteuer = BigDecimal.ZERO;

      for (Buchung buchung : buchungen)
      {
        BigDecimal betrag = buchung.getBetrag();

        if (betrag == null)
          betrag = BigDecimal.ZERO;

        BigDecimal steuerbetrag = getSteuerbetrag(buchung);

        summeBetrag = summeBetrag.add(betrag);
        summeSteuer = summeSteuer.add(steuerbetrag);

        table.addCell(createCell(buchung.getDatum() != null
            ? new JVDateFormatTTMMJJJJ().format(buchung.getDatum())
            : "", smallFont, Element.ALIGN_LEFT));

        table.addCell(
            createCell(buchung.getZweck(), smallFont, Element.ALIGN_LEFT));

        table.addCell(
            createCell(buchung.getName(), smallFont, Element.ALIGN_LEFT));

        table.addCell(createCell(Einstellungen.BIGDECIMALFORMAT.format(betrag),
            smallFont, Element.ALIGN_RIGHT));

        String steuersatz = "";

        if (buchung.getSteuer() != null)
        {
          steuersatz = Einstellungen.BIGDECIMALFORMAT
              .format(buchung.getSteuer().getSatz()) + " %";
        }

        table.addCell(createCell(steuersatz, smallFont, Element.ALIGN_RIGHT));

        table.addCell(
            createCell(Einstellungen.BIGDECIMALFORMAT.format(steuerbetrag),
                smallFont, Element.ALIGN_RIGHT));

        table.addCell(
            createCell(getKonto(buchung), smallFont, Element.ALIGN_LEFT));
      }

      PdfPCell sumLabel = createCell("Summen", redFont, Element.ALIGN_RIGHT);

      sumLabel.setColspan(3);
      sumLabel.setBackgroundColor(new BaseColor(245, 245, 245));

      table.addCell(sumLabel);

      table.addCell(
          createCell(Einstellungen.BIGDECIMALFORMAT.format(summeBetrag),
              redFont, Element.ALIGN_RIGHT));

      table.addCell(createCell("", redFont, Element.ALIGN_RIGHT));

      table.addCell(
          createCell(Einstellungen.BIGDECIMALFORMAT.format(summeSteuer),
              redFont, Element.ALIGN_RIGHT));

      table.addCell(createCell("", redFont, Element.ALIGN_LEFT));

      doc.add(table);

      addBeleg(doc, writer, beleg, normalFont, redFont);

      monitor.setPercentComplete(++i * 100 / belegMap.size());
    }

    doc.close();

    for (PdfReader reader : pdfReaders)
    {
      reader.close();
    }

    pdfReaders.clear();
  }// ===============================================
   // Belegformat erkennen
   // ===============================================

  private void addBeleg(Document doc, PdfWriter writer, Beleg beleg,
      Font normalFont, Font redFont)
      throws ApplicationException, IOException, DocumentException
  {
    File file = beleg.getFile();

    if (file == null || !file.isFile() || !file.canRead())
    {
      throw new ApplicationException(
          "Belegdatei nicht vorhanden oder nicht lesbar.");
    }

    String name = file.getName().toLowerCase();

    if (name.endsWith(".pdf"))
    {
      addPdfBeleg(doc, writer, beleg, file);
    }
    else if (name.endsWith(".jpg") || name.endsWith(".jpeg")
        || name.endsWith(".png"))
    {
      addBildBeleg(doc, writer, beleg, file);
    }
    else if (name.endsWith(".txt"))
    {
      addTextBeleg(doc, writer, beleg, file, normalFont);
    }
    else
    {
      throw new ApplicationException(
          "Nicht unterstütztes Belegformat: " + name);
    }
  }

  // ===============================================
  // PDF-Beleg
  // ===============================================

  private void addPdfBeleg(Document doc, PdfWriter writer, Beleg beleg,
      File file) throws IOException, DocumentException
  {
    PdfReader reader = new PdfReader(file.getAbsolutePath());

    // Reader muss bis zum Schließen des Dokuments
    // geöffnet bleiben.
    pdfReaders.add(reader);

    for (int p = 1; p <= reader.getNumberOfPages(); p++)
    {
      PdfImportedPage page = writer.getImportedPage(reader, p);

      boolean firstPage = p == 1;

      float availableHeight;

      if (firstPage)
      {
        availableHeight = writer.getVerticalPosition(true) - MARGIN - SPACING;

        if (availableHeight < 80)
        {
          doc.newPage();
          addBelegKopf(writer, beleg);

          availableHeight = PageSize.A4.getHeight() - HEADER_HEIGHT - MARGIN;
        }
      }
      else
      {
        doc.newPage();
        addBelegKopf(writer, beleg);

        availableHeight = PageSize.A4.getHeight() - HEADER_HEIGHT - MARGIN;
      }

      float availableWidth = PageSize.A4.getWidth() - 2 * MARGIN;

      float scale = Math.min(availableWidth / page.getWidth(),
          availableHeight / page.getHeight());

      float width = page.getWidth() * scale;
      float height = page.getHeight() * scale;

      float x = (PageSize.A4.getWidth() - width) / 2;
      float y = MARGIN;

      writer.getDirectContent().addTemplate(page, scale, 0, 0, scale, x, y);
    }
  }

  // ===============================================
  // Bildbeleg
  // ===============================================

  private void addBildBeleg(Document doc, PdfWriter writer, Beleg beleg,
      File file) throws MalformedURLException, IOException, DocumentException
  {
    Image image = Image.getInstance(file.getAbsolutePath());

    float availableHeight = writer.getVerticalPosition(true) - MARGIN - SPACING;

    if (availableHeight < 80)
    {
      doc.newPage();
      addBelegKopf(writer, beleg);

      availableHeight = PageSize.A4.getHeight() - HEADER_HEIGHT - MARGIN;
    }

    float availableWidth = PageSize.A4.getWidth() - 2 * MARGIN;

    image.scaleToFit(availableWidth, availableHeight);

    float x = (PageSize.A4.getWidth() - image.getScaledWidth()) / 2;

    float y = MARGIN;

    image.setAbsolutePosition(x, y);

    writer.getDirectContent().addImage(image);
  }

  // ===============================================
  // TXT-Beleg
  // ===============================================

  private void addTextBeleg(Document doc, PdfWriter writer, Beleg beleg,
      File file, Font normalFont) throws IOException, DocumentException
  {
    byte[] bytes = Files.readAllBytes(file.toPath());

    String text = new String(bytes, StandardCharsets.UTF_8);

    if (text.indexOf('\uFFFD') >= 0)
    {
      text = new String(bytes, Charset.forName("windows-1252"));
    }

    // UTF-8-BOM entfernen
    if (!text.isEmpty() && text.charAt(0) == '\uFEFF')
    {
      text = text.substring(1);
    }

    // Einheitliche Zeilenumbrüche
    text = text.replace("\r\n", "\n");
    text = text.replace('\r', '\n');

    // Formfeed als expliziten Seitenumbruch behandeln
    String[] sections = text.split("\f", -1);

    for (int i = 0; i < sections.length; i++)
    {
      if (i > 0)
      {
        doc.newPage();
        addBelegKopf(writer, beleg);
      }

      Paragraph paragraph = new Paragraph(sections[i], normalFont);

      paragraph.setLeading(11);
      paragraph.setAlignment(Element.ALIGN_LEFT);
      paragraph.setSpacingBefore(5);
      paragraph.setSpacingAfter(5);

      doc.add(paragraph);
    }
  }

  // ===============================================
  // Wiederholter Belegkopf
  // ===============================================

  private void addBelegKopf(PdfWriter writer, Beleg beleg)
      throws DocumentException, RemoteException
  {
    PdfContentByte cb = writer.getDirectContent();

    ColumnText ct = new ColumnText(cb);

    Paragraph verein = new Paragraph(VEREINSNAME, kopfRotFont);

    verein.setAlignment(Element.ALIGN_CENTER);
    verein.setSpacingAfter(3);

    Paragraph info = new Paragraph("Belegnummer: " + getBelegnummer(beleg)
        + "     Belegdatum: " + getBelegdatum(beleg), kopfFont);

    info.setAlignment(Element.ALIGN_CENTER);

    ct.addElement(verein);
    ct.addElement(info);

    ct.setSimpleColumn(MARGIN, PageSize.A4.getHeight() - HEADER_HEIGHT,
        PageSize.A4.getWidth() - MARGIN, PageSize.A4.getHeight() - 10);

    ct.go();

    cb.setColorStroke(BaseColor.RED);
    cb.setLineWidth(0.5f);

    cb.moveTo(MARGIN, PageSize.A4.getHeight() - HEADER_HEIGHT);

    cb.lineTo(PageSize.A4.getWidth() - MARGIN,
        PageSize.A4.getHeight() - HEADER_HEIGHT);

    cb.stroke();
  }
  // ===============================================
  // Tabellenzelle
  // ===============================================

  private PdfPCell createCell(String value, Font font, int alignment)
  {
    PdfPCell cell = new PdfPCell(new Phrase(value != null ? value : "", font));

    cell.setHorizontalAlignment(alignment);
    cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
    cell.setPadding(4);
    cell.setBorderColor(BaseColor.LIGHT_GRAY);

    return cell;
  }

  // ===============================================
  // Steuerbetrag berechnen
  // ===============================================

  private BigDecimal getSteuerbetrag(Buchung buchung) throws RemoteException
  {
    if (buchung.getSteuer() == null || buchung.getBetrag() == null)
      return BigDecimal.ZERO;

    BigDecimal satz = buchung.getSteuer().getSatz();

    if (satz == null)
      return BigDecimal.ZERO;

    return buchung.getBetrag().multiply(satz).divide(new BigDecimal("100"), 2,
        RoundingMode.HALF_UP);
  }

  // ===============================================
  // Belegnummer
  // An deine JVerein-Version anpassen
  // ===============================================

  private String getBelegnummer(Beleg beleg) throws RemoteException
  {
    return "";
  }

  // ===============================================
  // Belegdatum
  // An deine JVerein-Version anpassen
  // ===============================================

  private String getBelegdatum(Beleg beleg) throws RemoteException
  {
    return "";
  }

  // ===============================================
  // Buchungskonto
  // An deine JVerein-Version anpassen
  // ===============================================

  private String getKonto(Buchung buchung) throws RemoteException
  {
    return "";
  }

  // ===============================================
  // Belegvergleich
  // ===============================================

  private Beleg findBeleg(Map<Beleg, ?> map, Beleg beleg) throws RemoteException
  {
    for (Beleg b : map.keySet())
    {
      if (BeanUtil.equals(b, beleg))
        return b;
    }

    return beleg;
  }

  // ===============================================
  // Dateiname
  // ===============================================

  @Override
  public String getDateiname(Object object)
  {
    return VorlageUtil.getName(VorlageTyp.BELEG_BUCHUNGEN_DATEINAME, null);
  }

  // ===============================================
  // Exportdialog
  // ===============================================

  @Override
  public int getExportDialogOptions()
  {
    return 0;
  }

}
