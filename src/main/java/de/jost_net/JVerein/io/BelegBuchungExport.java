package de.jost_net.JVerein.io;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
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

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.control.BuchungsControl;
import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog;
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

  private static final float MIN_HEIGHT = 80;

  private final List<PdfReader> pdfReaders = new ArrayList<>();

  private String title;

  private BigDecimal summeBetrag;

  @Override
  public String getName()
  {
    return "Beleg mit aufgedrucken Buchungsdaten";
  }

  @Override
  public IOFormat[] getIOFormats(Class<?> objectType)
  {
    if (objectType != BuchungListeView.class)
    {
      return null;
    }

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

    // TODO auf andere Weise die Liste holen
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
    {
      throw new ApplicationException("Datei ist ein Verzeichnis");
    }

    if (objects == null || objects.length == 0)
    {
      throw new ApplicationException("Keine Buchungen vorhanden.");
    }

    Map<Beleg, List<Buchung>> belegMap = new HashMap<>();
    List<Buchung> buchungOhneBeleg = new ArrayList<>();

    for (Object o : objects)
    {
      if (o instanceof Buchung buchung)
      {
        DBIterator<Beleg> it = buchung.getBelegList();
        if (!it.hasNext())
        {
          buchungOhneBeleg.add(buchung);
        }
        while (it.hasNext())
        {
          Beleg beleg = findBeleg(belegMap, it.next());
          belegMap.computeIfAbsent(beleg, k -> new ArrayList<>()).add(buchung);
        }
      }
    }

    if (belegMap.isEmpty())
    {
      throw new ApplicationException(
          "Keine Belege zu den Buchungen vorhanden.");
    }

    Document doc = new Document(
        params.getQuerformat() ? PageSize.A4.rotate() : PageSize.A4,
        params.getLinks(), params.getRechts(), params.getOben(),
        params.getUnten());
    PdfWriter writer = PdfWriter.getInstance(doc, new FileOutputStream(file));
    doc.open();

    title = (String) Einstellungen.getEinstellung(Property.NAME);

    int i = 0;
    for (Entry<Beleg, List<Buchung>> entry : belegMap.entrySet())
    {
      Beleg beleg = entry.getKey();

      if (i > 0)
      {
        doc.newPage();
      }
      addBuchung(doc, writer, params, beleg, entry.getValue());

      addBeleg(doc, params, writer, beleg);

      monitor.setPercentComplete(++i * 100 / belegMap.size());
    }
    if (!buchungOhneBeleg.isEmpty())
    {
      doc.newPage();
      addBuchung(doc, writer, params, null, buchungOhneBeleg);
    }
    doc.close();

    for (PdfReader reader : pdfReaders)
    {
      reader.close();
    }
    pdfReaders.clear();
  }

  private void addBuchung(Document doc, PdfWriter writer,
      ExportLayoutParam params, Beleg beleg, List<Buchung> buchungen)
      throws DocumentException, RemoteException
  {
    addBelegKopf(doc, writer, params, beleg, 0, 0);

    PdfPTable table = new PdfPTable(9);
    table.setWidthPercentage(100);
    table.setWidths(
        new float[] { 1.5f, 3.0f, 2.5f, 1.5f, 1.2f, 1.8f, 1.5f, 1.5f, 1.5f });
    table.setHeaderRows(1);

    String[] headers = { "Datum", "Text", "Name", "Betrag", "Steuersatz",
        "Netto", "Konto", "Buchungsart", "Buchungsklasse" };
    for (String header : headers)
    {
      PdfPCell cell = createCell(header, params.getFontHeader(),
          Element.ALIGN_CENTER);
      cell.setBackgroundColor(params.getColorHeader());
      table.addCell(cell);
    }

    summeBetrag = BigDecimal.ZERO;
    BigDecimal summeNetto = BigDecimal.ZERO;

    for (Buchung buchung : buchungen)
    {
      BigDecimal betrag = buchung.getBetrag();

      if (betrag == null)
        betrag = BigDecimal.ZERO;

      summeBetrag = summeBetrag.add(betrag);
      summeNetto = summeNetto.add(buchung.getNetto());

      table.addCell(createCell(buchung.getDatum() != null
          ? new JVDateFormatTTMMJJJJ().format(buchung.getDatum())
          : "", params.getFontNormal(), Element.ALIGN_LEFT));

      table.addCell(createCell(buchung.getZweck(), params.getFontNormal(),
          Element.ALIGN_LEFT));

      table.addCell(createCell(buchung.getName(), params.getFontNormal(),
          Element.ALIGN_LEFT));

      table.addCell(createCell(Einstellungen.BIGDECIMALFORMAT.format(betrag),
          params.getFontNormal(), Element.ALIGN_RIGHT));

      String steuersatz = "";
      if (buchung.getSteuer() != null)
      {
        steuersatz = Einstellungen.BIGDECIMALFORMAT
            .format(buchung.getSteuer().getSatz()) + " %";
      }
      table.addCell(
          createCell(steuersatz, params.getFontNormal(), Element.ALIGN_RIGHT));

      table.addCell(
          createCell(Einstellungen.BIGDECIMALFORMAT.format(buchung.getNetto()),
              params.getFontNormal(), Element.ALIGN_RIGHT));

      table.addCell(createCell(buchung.getKonto().getNummer(),
          params.getFontNormal(), Element.ALIGN_LEFT));

      table.addCell(createCell(buchung.getBuchungsart().getBezeichnung(),
          params.getFontNormal(), Element.ALIGN_LEFT));

      table.addCell(createCell(buchung.getBuchungsklasse().getBezeichnung(),
          params.getFontNormal(), Element.ALIGN_LEFT));
    }

    PdfPCell sumLabel = createCell("Summen", params.getFontFett(),
        Element.ALIGN_RIGHT);

    sumLabel.setColspan(3);
    sumLabel.setBackgroundColor(params.getColorTable());
    table.addCell(sumLabel);

    table.addCell(createCell(Einstellungen.BIGDECIMALFORMAT.format(summeBetrag),
        params.getFontFett(), Element.ALIGN_RIGHT, params.getColorTable()));

    table.addCell(createCell("", params.getFontFett(), Element.ALIGN_RIGHT,
        params.getColorTable()));

    table.addCell(createCell(Einstellungen.BIGDECIMALFORMAT.format(summeNetto),
        params.getFontFett(), Element.ALIGN_RIGHT, params.getColorTable()));

    table.addCell(createCell("", params.getFontFett(), Element.ALIGN_LEFT,
        params.getColorTable()));
    table.addCell(createCell("", params.getFontFett(), Element.ALIGN_LEFT,
        params.getColorTable()));
    table.addCell(createCell("", params.getFontFett(), Element.ALIGN_LEFT,
        params.getColorTable()));

    doc.add(table);
  }

  private void addBeleg(Document doc, ExportLayoutParam params,
      PdfWriter writer, Beleg beleg) throws IOException, DocumentException
  {
    try
    {
      File file = beleg.getFile();

      if (writer.getVerticalPosition(true) - params.getUnten() < MIN_HEIGHT)
      {
        doc.newPage();
        addBelegKopf(doc, writer, params, beleg, 0, 0);
      }

      String mimeType = Files.probeContentType(file.toPath());

      if ("application/pdf".equals(mimeType))
      {
        addPdfBeleg(doc, params, writer, beleg, file);
      }
      else if ("image/jpeg".equals(mimeType) || "image/png".equals(mimeType))
      {
        addBildBeleg(doc, writer, params, beleg, file);
      }
      else if ("text/plain".equals(mimeType))
      {
        addTextBeleg(doc, beleg, file, params.getFontNormal());
      }
      else
      {
        addFehlertext(doc, writer, params,
            "Nicht unterstütztes Belegformat: " + mimeType);
      }
    }
    catch (ApplicationException e)
    {
      addFehlertext(doc, writer, params, e.getMessage());
    }
  }

  private void addFehlertext(Document doc, PdfWriter writer,
      ExportLayoutParam params, String text) throws DocumentException
  {
    Font font = new Font(params.getFontNormal());
    font.setSize(20);

    Paragraph paragraph = new Paragraph(text, font);
    paragraph.setAlignment(Element.ALIGN_CENTER);
    paragraph.setSpacingBefore(20);
    doc.add(paragraph);
  }

  private void addPdfBeleg(Document doc, ExportLayoutParam params,
      PdfWriter writer, Beleg beleg, File file)
      throws IOException, DocumentException
  {
    PdfReader reader = new PdfReader(file.getAbsolutePath());
    // Reader muss bis zum Schließen des Dokuments geöffnet bleiben.
    pdfReaders.add(reader);

    for (int p = 1; p <= reader.getNumberOfPages(); p++)
    {
      if (p > 1)
      {
        doc.newPage();
        addBelegKopf(doc, writer, params, beleg, p, reader.getNumberOfPages());
      }

      float availableHeight = writer.getVerticalPosition(true)
          - params.getUnten();
      float availableWidth = doc.getPageSize().getWidth() - params.getLinks()
          - params.getRechts();

      PdfImportedPage page = writer.getImportedPage(reader, p);
      float scale = Math.min(availableWidth / page.getWidth(),
          availableHeight / page.getHeight());

      float x = (availableWidth - page.getWidth() * scale) / 2
          + params.getLinks();
      float y = (availableHeight - page.getHeight() * scale) / 2
          + params.getUnten();

      writer.getDirectContent().addTemplate(page, scale, 0, 0, scale, x, y);
    }
  }

  private void addBildBeleg(Document doc, PdfWriter writer,
      ExportLayoutParam params, Beleg beleg, File file)
      throws MalformedURLException, IOException, DocumentException
  {
    Image image = Image.getInstance(file.getAbsolutePath());

    float availableHeight = writer.getVerticalPosition(true)
        - params.getUnten();
    float availableWidth = doc.getPageSize().getWidth() - params.getLinks()
        - params.getRechts();
    image.scaleToFit(availableWidth, availableHeight);

    float x = (availableWidth - image.getScaledWidth()) / 2 + params.getLinks();
    float y = (availableHeight - image.getScaledHeight()) / 2
        + params.getUnten();

    image.setAbsolutePosition(x, y);

    writer.getDirectContent().addImage(image);
  }

  private void addTextBeleg(Document doc, Beleg beleg, File file, Font font)
      throws IOException, DocumentException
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

    Paragraph paragraph = new Paragraph(
        text.replace("\r\n", "\n").replace('\r', '\n'), font);
    paragraph.setLeading(11);
    paragraph.setAlignment(Element.ALIGN_LEFT);
    paragraph.setSpacingBefore(5);
    paragraph.setSpacingAfter(5);
    doc.add(paragraph);
  }

  private void addBelegKopf(Document doc, PdfWriter writer,
      ExportLayoutParam params, Beleg beleg, int seite, int seitenGes)
      throws DocumentException, RemoteException
  {
    Paragraph verein = new Paragraph(title, params.getFontHeader());
    verein.setAlignment(Element.ALIGN_CENTER);
    verein.setSpacingAfter(3);
    doc.add(verein);

    StringBuilder sb = new StringBuilder();
    if (beleg != null)
    {
      sb.append("Belegnummer: ");
      sb.append(beleg.getBelegnummer());
      sb.append("     Belegdatum: ");
      sb.append(new JVDateFormatTTMMJJJJ().format(beleg.getDatum()));
    }
    else
    {
      sb.append("Buchungen ohne Beleg");
    }
    if (seitenGes > 0)
    {
      if (summeBetrag != null && summeBetrag.signum() != 0)
      {
        sb.append("    Summe: ");
        sb.append(Einstellungen.BIGDECIMALFORMAT.format(summeBetrag));
      }

      sb.append("   Seite ");
      sb.append(seite);
      sb.append(" von ");
      sb.append(seitenGes);
    }

    Paragraph info = new Paragraph(sb.toString(), params.getFontNormal());
    info.setAlignment(Element.ALIGN_CENTER);
    info.setSpacingAfter(10);
    doc.add(info);

    PdfContentByte cb = writer.getDirectContent();

    cb.setLineWidth(0.5f);
    cb.moveTo(params.getLinks(), writer.getVerticalPosition(true));
    cb.lineTo(doc.getPageSize().getWidth() - params.getRechts(),
        writer.getVerticalPosition(true));
    cb.stroke();
  }

  private PdfPCell createCell(String value, Font font, int alignment)
  {
    return createCell(value, font, alignment, null);
  }

  private PdfPCell createCell(String value, Font font, int alignment,
      BaseColor bg)
  {
    PdfPCell cell = new PdfPCell(new Phrase(value != null ? value : "", font));
    cell.setBackgroundColor(bg);
    cell.setHorizontalAlignment(alignment);
    cell.setVerticalAlignment(Element.ALIGN_MIDDLE);
    cell.setBorderColor(BaseColor.LIGHT_GRAY);
    return cell;
  }

  private Beleg findBeleg(Map<Beleg, ?> map, Beleg beleg) throws RemoteException
  {
    for (Beleg b : map.keySet())
    {
      if (BeanUtil.equals(b, beleg))
        return b;
    }
    return beleg;
  }

  @Override
  public String getDateiname(Object object)
  {
    return VorlageUtil.getName(VorlageTyp.BELEG_BUCHUNGEN_DATEINAME, null);
  }

  @Override
  public int getExportDialogOptions()
  {
    return AbstractPartExportDialog.OPTION_FILTER_PARAMS;
  }

}
