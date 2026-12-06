/**********************************************************************
 * Copyright (c) by Heiner Jostkleigrewe
 * This program is free software: you can redistribute it and/or modify it under the terms of the
 * GNU General Public License as published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 *  This program is distributed in the hope that it will be useful,  but WITHOUT ANY WARRANTY; without
 *  even the implied warranty of  MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See
 *  the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License along with this program.  If not,
 * see <http://www.gnu.org/licenses/>.
 *
 * heiner@jverein.de
 * www.jverein.de
 **********************************************************************/
package de.jost_net.JVerein.gui.control;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.Date;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.eclipse.swt.graphics.RGB;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog.ExportArt;
import de.jost_net.JVerein.gui.dialogs.SaldoPartExportDialog;
import de.jost_net.JVerein.gui.dialogs.TabelleSpaltenAuswahlDialog;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.io.JahresvergleichDaten;
import de.jost_net.JVerein.io.JahresvergleichDaten.Abschnitt;
import de.jost_net.JVerein.io.JahresvergleichDaten.Kennzahl;
import de.jost_net.JVerein.io.JahresvergleichDaten.Werte;
import de.jost_net.JVerein.io.JahresvergleichDaten.Zeilentyp;
import de.jost_net.JVerein.io.JahresvergleichPDF;
import de.jost_net.JVerein.keys.JahresvergleichHorizont;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.server.PseudoDBObject;
import de.jost_net.JVerein.util.Geschaeftsjahr;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.formatter.CurrencyFormatter;
import de.willuhn.jameica.gui.input.CheckboxInput;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.jameica.gui.parts.Column;
import de.willuhn.jameica.gui.parts.PanelButton;
import de.willuhn.jameica.gui.util.Color;
import de.willuhn.jameica.gui.util.Font;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.jameica.system.Settings;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

/** Erstellt den Vergleich des aktuellen Geschäftsjahrs mit seinem Vorgänger. */
public class JahresvergleichControl
{
  private final AbstractView view;

  private final Settings settings;

  private Geschaeftsjahr aktuellesJahr;

  private Geschaeftsjahr vorjahr;

  private SelectInput aktuellesJahrInput;
  private SelectInput vorjahrInput;

  private TextInput zeitraumAktuellInput;
  private TextInput zeitraumVorjahrInput;

  private final Map<Abschnitt, JVereinTablePart> tableParts =
      new LinkedHashMap<>();

  private Abschnitt aktiverAbschnitt = Abschnitt.GESAMT;

  private List<Integer> geschaeftsjahre;

  private CheckboxInput gesamtUebersichtInput;
  private CheckboxInput buchungsartenvergleichInput;
  private CheckboxInput projektvergleichInput;

  public JahresvergleichControl(AbstractView view)
  {
    this.view = view;
    settings = new Settings(getClass());
    settings.setStoreWhenRead(true);
  }

  public String getZeitraumAktuell() throws Exception
  {
    return new JVDateFormatTTMMJJJJ().format(getAusgewaehltesJahr(true)
        .getBeginnGeschaeftsjahr()) + " - "
        + new JVDateFormatTTMMJJJJ().format(getAusgewaehltesJahr(true)
            .getEndeGeschaeftsjahr());
  }

  public String getZeitraumVorjahr() throws Exception
  {
    return new JVDateFormatTTMMJJJJ().format(getAusgewaehltesJahr(false)
        .getBeginnGeschaeftsjahr()) + " - "
        + new JVDateFormatTTMMJJJJ().format(getAusgewaehltesJahr(false)
            .getEndeGeschaeftsjahr());
  }

  public PanelButton getPDFPanelButton()
  {
    return new PanelButton("file-pdf.png", context -> exportPDF(), "PDF");
  }

  public SelectInput getAktuellesJahrInput() throws Exception
  {
    if (aktuellesJahrInput == null)
    {
      aktuellesJahrInput = new SelectInput(getGeschaeftsjahre(),
          getGespeichertesJahr("aktuellesJahr",
              getAktuellesJahr().getBeginnGeschaeftsjahrjahr()));
      aktuellesJahrInput.addListener(e -> aktualisiereAnzeige());
    }
    return aktuellesJahrInput;
  }

  public SelectInput getVorjahrInput() throws Exception
  {
    if (vorjahrInput == null)
    {
      vorjahrInput = new SelectInput(getGeschaeftsjahre(),
          getGespeichertesJahr("vergleichsjahr",
              getVorjahr().getBeginnGeschaeftsjahrjahr()));
      vorjahrInput.addListener(e -> aktualisiereAnzeige());
    }
    return vorjahrInput;
  }

  public TextInput getZeitraumAktuellInput() throws Exception
  {
    if (zeitraumAktuellInput == null)
    {
      zeitraumAktuellInput = new TextInput(getZeitraumAktuell());
      zeitraumAktuellInput.disable();
    }
    return zeitraumAktuellInput;
  }

  public TextInput getZeitraumVorjahrInput() throws Exception
  {
    if (zeitraumVorjahrInput == null)
    {
      zeitraumVorjahrInput = new TextInput(getZeitraumVorjahr());
      zeitraumVorjahrInput.disable();
    }
    return zeitraumVorjahrInput;
  }

  public CheckboxInput getGesamtUebersichtInput() throws Exception
  {
    if (gesamtUebersichtInput == null)
    {
      gesamtUebersichtInput = erstellePDFAuswahl();
    }
    return gesamtUebersichtInput;
  }

  public CheckboxInput getBuchungsartenvergleichInput() throws Exception
  {
    if (buchungsartenvergleichInput == null)
    {
      buchungsartenvergleichInput = erstellePDFAuswahl();
    }
    return buchungsartenvergleichInput;
  }

  public CheckboxInput getProjektvergleichInput() throws Exception
  {
    if (projektvergleichInput == null && projekteAktiviert())
    {
      projektvergleichInput = erstellePDFAuswahl();
    }
    return projektvergleichInput;
  }

  private CheckboxInput erstellePDFAuswahl()
  {
    return new CheckboxInput(true);
  }

  private boolean projekteAktiviert() throws RemoteException
  {
    return Boolean.TRUE.equals(Einstellungen.getEinstellung(
        Einstellungen.Property.PROJEKTEANZEIGEN));
  }

  public JVereinTablePart getGesamtTablePart() throws Exception
  {
    return getTablePart(Abschnitt.GESAMT);
  }

  public JVereinTablePart getBuchungsartenTablePart() throws Exception
  {
    return getTablePart(Abschnitt.BUCHUNGSART);
  }

  public JVereinTablePart getProjektTablePart() throws Exception
  {
    return projekteAktiviert() ? getTablePart(Abschnitt.PROJEKT) : null;
  }

  private JVereinTablePart getTablePart(Abschnitt abschnitt) throws Exception
  {
    JVereinTablePart tablePart = tableParts.get(abschnitt);
    if (tablePart == null)
    {
      tablePart = new JVereinTablePart(new ArrayList<>(), null)
      {
        @Override
        protected void orderBy(int index)
        {
          // Die Reihenfolge im Bericht folgt der fachlichen Gliederung.
        }

        @Override
        protected void orderBy(String colName)
        {
          // Gespeicherte Sortierungen dürfen die Berichtsgliederung nicht ändern.
        }
      };
      tablePart.setTableName(getAbschnittName(abschnitt));
      tablePart.addColumn("Position", "position");
      tablePart.addColumn("Aktuell", "aktuell",
          new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT), false,
          Column.ALIGN_RIGHT);
      tablePart.addColumn("Vorjahr", "vorjahr",
          new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT), false,
          Column.ALIGN_RIGHT);
      tablePart.addColumn("Veränderung", "veraenderung",
          new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT), false,
          Column.ALIGN_RIGHT);
      tablePart.addColumn("Veränderung %", "veraenderungProzent");
      tablePart.setFormatter(item -> {
        try
        {
          PseudoDBObject zeile = (PseudoDBObject) item.getData();
          Zeilentyp typ = (Zeilentyp) zeile.getAttribute("zeilentyp");
          Kennzahl kennzahl = (Kennzahl) zeile.getAttribute("kennzahl");
          if (typ == Zeilentyp.GRUPPENKOPF
              || typ == Zeilentyp.ZWISCHENSUMME)
          {
            item.setBackground(getHelleHervorhebungsfarbe());
            item.setFont(Font.BOLD.getSWTFont());
          }
          else if (abschnitt == Abschnitt.PROJEKT
              && kennzahl == Kennzahl.SALDO)
          {
            item.setFont(Font.BOLD.getSWTFont());
          }
        }
        catch (RemoteException e)
        {
          Logger.error("Fehler beim Formatieren des Jahresvergleichs.", e);
        }
      });
      tableParts.put(abschnitt, tablePart);
    }
    return tablePart;
  }

  public void setAktiverAbschnitt(Abschnitt abschnitt)
  {
    this.aktiverAbschnitt = abschnitt;
  }

  public PanelButton getCSVPanelButton()
  {
    return new PanelButton("xsd.png", context -> {
      try
      {
        JVereinTablePart tablePart = tableParts.get(aktiverAbschnitt);
        if (tablePart == null)
        {
          throw new ApplicationException("Keine Tabelle vorhanden!");
        }
        tablePart.export(VorlageUtil.getName(VorlageTyp.JAHRESVERGLEICH_TITEL),
            VorlageUtil.getName(VorlageTyp.JAHRESVERGLEICH_SUBTITEL),
            VorlageUtil.getName(VorlageTyp.JAHRESVERGLEICH_DATEINAME),
            ExportArt.CSV, null);
      }
      catch (OperationCanceledException | ApplicationException e)
      {
        throw e;
      }
      catch (Exception e)
      {
        Logger.error("Fehler beim CSV-Export des Jahresvergleichs.", e);
        throw new ApplicationException(
            "Fehler beim CSV-Export des Jahresvergleichs.", e);
      }
    }, "CSV");
  }

  public PanelButton getSpaltenPanelButton()
  {
    return new PanelButton("document-properties.png", context -> {
      try
      {
        new TabelleSpaltenAuswahlDialog(
            tableParts.values().toArray(new JVereinTablePart[0])).open();
      }
      catch (OperationCanceledException | ApplicationException e)
      {
        throw e;
      }
      catch (Exception e)
      {
        Logger.error("Fehler beim Spalten-Auswahl-Dialog", e);
        throw new ApplicationException("Fehler beim Spalten-Auswahl-Dialog");
      }
    }, "Spalten auswählen");
  }

  private Geschaeftsjahr getAktuellesJahr() throws Exception
  {
    if (aktuellesJahr == null)
    {
      aktuellesJahr = new Geschaeftsjahr(new Date());
    }
    return aktuellesJahr;
  }

  private Geschaeftsjahr getVorjahr() throws Exception
  {
    if (vorjahr == null)
    {
      vorjahr = new Geschaeftsjahr(
          getAktuellesJahr().getBeginnGeschaeftsjahrjahr() - 1);
    }
    return vorjahr;
  }

  private Geschaeftsjahr getAusgewaehltesJahr(boolean aktuell) throws Exception
  {
    SelectInput input = aktuell ? aktuellesJahrInput : vorjahrInput;
    Object value = input == null ? null : input.getValue();
    if (value instanceof Number)
    {
      return new Geschaeftsjahr(((Number) value).intValue());
    }
    return aktuell ? getAktuellesJahr() : getVorjahr();
  }

  private List<Integer> getGeschaeftsjahre() throws Exception
  {
    if (geschaeftsjahre != null)
    {
      return geschaeftsjahre;
    }
    int aktuellesGeschaeftsjahr = getAktuellesJahr()
        .getBeginnGeschaeftsjahrjahr();
    Object horizontEinstellung = Einstellungen
        .getEinstellung(Einstellungen.Property.JAHRESVERGLEICHHORIZONT);
    int anzahlJahre = horizontEinstellung instanceof Integer
        ? (Integer) horizontEinstellung : JahresvergleichHorizont.JAHRE_10;
    if (!JahresvergleichHorizont.isValid(anzahlJahre))
    {
      anzahlJahre = JahresvergleichHorizont.JAHRE_10;
    }
    geschaeftsjahre = new ArrayList<>();
    for (int i = 0; i < anzahlJahre; i++)
    {
      geschaeftsjahre.add(aktuellesGeschaeftsjahr - i);
    }
    return geschaeftsjahre;
  }

  private int getGespeichertesJahr(String setting, int standard)
      throws Exception
  {
    String gespeicherterWert = settings.getString(setting,
        Integer.toString(standard));
    try
    {
      int jahr = Integer.parseInt(gespeicherterWert);
      return getGeschaeftsjahre().contains(jahr) ? jahr : standard;
    }
    catch (NumberFormatException e)
    {
      return standard;
    }
  }

  private void aktualisiereAnzeige()
  {
    try
    {
      speichereJahresauswahl();
      if (zeitraumAktuellInput != null)
      {
        zeitraumAktuellInput.setValue(getZeitraumAktuell());
      }
      if (zeitraumVorjahrInput != null)
      {
        zeitraumVorjahrInput.setValue(getZeitraumVorjahr());
      }
      aktualisiereVergleichTableParts();
    }
    catch (Exception e)
    {
      Logger.error("Fehler beim Aktualisieren des Jahresvergleichs.", e);
    }
  }

  private void speichereJahresauswahl() throws Exception
  {
    if (aktuellesJahrInput != null)
    {
      settings.setAttribute("aktuellesJahr",
          Integer.toString(getAusgewaehltesJahr(true)
              .getBeginnGeschaeftsjahrjahr()));
    }
    if (vorjahrInput != null)
    {
      settings.setAttribute("vergleichsjahr",
          Integer.toString(getAusgewaehltesJahr(false)
              .getBeginnGeschaeftsjahrjahr()));
    }
  }

  public void aktualisiereVergleichTableParts()
  {
    if (tableParts.isEmpty())
    {
      return;
    }
    try
    {
      EnumSet<Abschnitt> abschnitte = EnumSet.copyOf(tableParts.keySet());
      JahresvergleichDaten daten = erstelleDaten(abschnitte);
      for (Map.Entry<Abschnitt, JVereinTablePart> entry : tableParts.entrySet())
      {
        Abschnitt abschnitt = entry.getKey();
        JVereinTablePart tablePart = entry.getValue();
        tablePart.removeAll();
        List<JahresvergleichDaten.Vergleichszeile> zeilen = daten
            .getZeilen(abschnitt);
        String vorherigerEintrag = null;
        for (JahresvergleichDaten.Vergleichszeile zeile : zeilen)
        {
          if (abschnitt == Abschnitt.BUCHUNGSART
              && zeile.getTyp() == Zeilentyp.GRUPPENKOPF)
          {
            if (vorherigerEintrag != null)
            {
              tablePart.addItem(erstelleTrennzeile());
            }
          }
          if (abschnitt == Abschnitt.PROJEKT)
          {
            if (vorherigerEintrag != null
                && !vorherigerEintrag.equals(zeile.getName()))
            {
              tablePart.addItem(erstelleTrennzeile());
            }
          }
          tablePart.addItem(erstelleVorschauZeile(abschnitt, zeile));
          vorherigerEintrag = zeile.getName();
        }
      }
    }
    catch (Exception e)
    {
      Logger.error("Fehler beim Aktualisieren der Jahresvergleichsvorschau.",
          e);
    }
  }

  private PseudoDBObject erstelleVorschauZeile(Abschnitt abschnitt,
      JahresvergleichDaten.Vergleichszeile zeile) throws RemoteException
  {
    PseudoDBObject item = new PseudoDBObject();
    item.setAttribute("abschnitt", abschnitt);
    item.setAttribute("zeilentyp", zeile.getTyp());
    item.setAttribute("kennzahl", zeile.getKennzahl());
    String position = zeile.getName();
    if (zeile.getTyp() == JahresvergleichDaten.Zeilentyp.NORMAL)
    {
      position += " - " + zeile.getKennzahl().getBezeichnung();
    }
    item.setAttribute("position", position);
    if (zeile.getTyp() == JahresvergleichDaten.Zeilentyp.GRUPPENKOPF)
    {
      return item;
    }
    item.setAttribute("aktuell", zeile.getAktuell());
    item.setAttribute("vorjahr", zeile.getVorjahr());
    item.setAttribute("veraenderung", zeile.getVeraenderung());
    item.setAttribute("veraenderungProzent", zeile.getVeraenderungProzent());
    return item;
  }

  private PseudoDBObject erstelleTrennzeile() throws RemoteException
  {
    PseudoDBObject item = new PseudoDBObject();
    item.setAttribute("position", "");
    item.setAttribute("trennzeile", Boolean.TRUE);
    return item;
  }

  private org.eclipse.swt.graphics.Color getHelleHervorhebungsfarbe()
  {
    RGB hintergrund = Color.BACKGROUND.getSWTColor().getRGB();
    RGB grau = Color.COMMENT.getSWTColor().getRGB();
    RGB helleresGrau = new RGB((hintergrund.red + grau.red) / 2,
        (hintergrund.green + grau.green) / 2,
        (hintergrund.blue + grau.blue) / 2);
    return new Color(null, helleresGrau).getSWTColor();
  }

  private String getAbschnittName(Abschnitt abschnitt)
  {
    switch (abschnitt)
    {
      case GESAMT:
        return "1. Gesamtübersicht";
      case BUCHUNGSART:
        return "2. Buchungsartenvergleich";
      case PROJEKT:
        return "3. Projektvergleich";
      default:
        return abschnitt.name();
    }
  }

  private void exportPDF() throws ApplicationException
  {
    try
    {
      EnumSet<Abschnitt> abschnitte = getAusgewaehlteAbschnitte();
      if (abschnitte.isEmpty())
      {
        throw new ApplicationException(
            "Bitte wählen Sie mindestens einen Bereich für den Bericht aus.");
      }
      JahresvergleichDaten daten = erstelleDaten(abschnitte);
      String aktuellerZeitraum = getZeitraumKurz(true);
      String vorherigerZeitraum = getZeitraumKurz(false);
      SaldoPartExportDialog dialog = new SaldoPartExportDialog(
          new JahresvergleichPDF(daten, abschnitte, aktuellerZeitraum,
              vorherigerZeitraum),
          new ArrayList<>(), "Jahresvergleich.Export.", ExportArt.PDF,
          VorlageUtil.getName(VorlageTyp.JAHRESVERGLEICH_TITEL),
          VorlageUtil.getName(VorlageTyp.JAHRESVERGLEICH_SUBTITEL),
          VorlageUtil.getName(VorlageTyp.JAHRESVERGLEICH_DATEINAME));
      if (!dialog.open())
      {
        throw new OperationCanceledException();
      }
    }
    catch (OperationCanceledException | ApplicationException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      Logger.error("Fehler beim Erstellen des Jahresvergleichs.", e);
      throw new ApplicationException(
          "Fehler beim Erstellen des Jahresvergleichs.", e);
    }
  }

  private String getZeitraumKurz(boolean aktuell) throws Exception
  {
    Geschaeftsjahr jahr = getAusgewaehltesJahr(aktuell);
    java.util.Calendar kalender = java.util.Calendar.getInstance();
    kalender.setTime(jahr.getEndeGeschaeftsjahr());
    int startjahr = jahr.getBeginnGeschaeftsjahrjahr();
    int endjahr = kalender.get(java.util.Calendar.YEAR);
    return startjahr == endjahr ? Integer.toString(startjahr)
        : startjahr + "/" + endjahr;
  }

  private EnumSet<Abschnitt> getAusgewaehlteAbschnitte()
  {
    EnumSet<Abschnitt> abschnitte = EnumSet.noneOf(Abschnitt.class);
    if (gesamtUebersichtInput != null
        && Boolean.TRUE.equals(gesamtUebersichtInput.getValue()))
    {
      abschnitte.add(Abschnitt.GESAMT);
    }
    if (buchungsartenvergleichInput != null
        && Boolean.TRUE.equals(buchungsartenvergleichInput.getValue()))
    {
      abschnitte.add(Abschnitt.BUCHUNGSART);
    }
    if (projektvergleichInput != null
        && Boolean.TRUE.equals(projektvergleichInput.getValue()))
    {
      abschnitte.add(Abschnitt.PROJEKT);
    }
    return abschnitte;
  }

  private JahresvergleichDaten erstelleDaten(EnumSet<Abschnitt> abschnitte)
      throws Exception
  {
    JahresvergleichDaten daten = new JahresvergleichDaten();
    Geschaeftsjahr aktuellesJahr = getAusgewaehltesJahr(true);
    Geschaeftsjahr vergleichsjahr = getAusgewaehltesJahr(false);
    List<PseudoDBObject> aktuellerSaldo = List.of();
    List<PseudoDBObject> vorherigerSaldo = List.of();
    if (abschnitte.contains(Abschnitt.GESAMT)
        || abschnitte.contains(Abschnitt.BUCHUNGSART))
    {
      SaldoPeriodenControl aktuell = new SaldoPeriodenControl(view,
          aktuellesJahr);
      SaldoPeriodenControl vorher = new SaldoPeriodenControl(view,
          vergleichsjahr);
      aktuellerSaldo = aktuell.getList();
      vorherigerSaldo = vorher.getList();
    }

    if (abschnitte.contains(Abschnitt.GESAMT))
    {
      BigDecimal[] summenAktuell = gesamtwerte(aktuellerSaldo);
      BigDecimal[] summenVorjahr = gesamtwerte(vorherigerSaldo);
      daten.add(Abschnitt.GESAMT, "Gesamt", Kennzahl.EINNAHMEN,
          summenAktuell[0], summenVorjahr[0]);
      daten.add(Abschnitt.GESAMT, "Gesamt", Kennzahl.AUSGABEN,
          summenAktuell[1], summenVorjahr[1]);
      daten.add(Abschnitt.GESAMT, "Gesamt", Kennzahl.SALDO,
          summenAktuell[2], summenVorjahr[2]);
    }

    if (abschnitte.contains(Abschnitt.BUCHUNGSART))
    {
      boolean detaillierteBuchungsarten = Boolean.TRUE.equals(
          Einstellungen.getEinstellung(
              Einstellungen.Property.BUCHUNGSKLASSEINBUCHUNG));
      addBuchungsklassenVergleich(daten, aktuellerSaldo, vorherigerSaldo,
          detaillierteBuchungsarten);
    }

    if (abschnitte.contains(Abschnitt.PROJEKT))
    {
      ProjektPeriodenControl projektAktuell = new ProjektPeriodenControl(view,
          aktuellesJahr);
      ProjektPeriodenControl projektVorjahr = new ProjektPeriodenControl(view,
          vergleichsjahr);
      addVergleich(daten, Abschnitt.PROJEKT,
          gruppiere(projektAktuell.getList(), true),
          gruppiere(projektVorjahr.getList(), true));
    }
    return daten;
  }

  private void addVergleich(JahresvergleichDaten daten, Abschnitt abschnitt,
      Aggregat aktuell, Aggregat vorjahr)
  {
    addVergleich(daten, abschnitt, aktuell, vorjahr, true);
  }

  private void addVergleich(JahresvergleichDaten daten, Abschnitt abschnitt,
      Aggregat aktuell, Aggregat vorjahr, boolean detaillierteKennzahlen)
  {
    Map<String, String> namen = new LinkedHashMap<>(aktuell.namen);
    vorjahr.namen.forEach(namen::putIfAbsent);
    daten.addBereich(abschnitt, namen, aktuell.werte, vorjahr.werte,
        detaillierteKennzahlen);
  }

  private void addBuchungsklassenVergleich(JahresvergleichDaten daten,
      List<PseudoDBObject> aktuell, List<PseudoDBObject> vorjahr,
      boolean detaillierteKennzahlen) throws RemoteException
  {
    BuchungsklassenDaten aktuelleDaten = gruppiereBuchungsklassen(aktuell);
    BuchungsklassenDaten vorherigeDaten = gruppiereBuchungsklassen(vorjahr);
    Map<String, String> gruppenNamen = new LinkedHashMap<>(
        aktuelleDaten.gruppenNamen);
    vorherigeDaten.gruppenNamen.forEach(gruppenNamen::putIfAbsent);
    Map<String, Map<String, String>> namen = new LinkedHashMap<>(
        aktuelleDaten.buchungsartNamen);
    vorherigeDaten.buchungsartNamen.forEach((key, value) ->
    {
      Map<String, String> gruppenNamenJeKlasse = namen.computeIfAbsent(key,
          ignored -> new LinkedHashMap<>());
      value.forEach(gruppenNamenJeKlasse::putIfAbsent);
    });
    daten.addBuchungsklassenBereich(Abschnitt.BUCHUNGSART, gruppenNamen,
        namen, aktuelleDaten.werte, vorherigeDaten.werte,
        detaillierteKennzahlen);
  }

  private BuchungsklassenDaten gruppiereBuchungsklassen(
      List<PseudoDBObject> zeilen) throws RemoteException
  {
    BuchungsklassenDaten daten = new BuchungsklassenDaten();
    for (PseudoDBObject zeile : zeilen)
    {
      if (!Integer.valueOf(AbstractSaldoControl.ART_DETAIL)
          .equals(zeile.getInteger(AbstractSaldoControl.ART)))
      {
        continue;
      }
      Integer anzahl = zeile.getInteger(AbstractSaldoControl.ANZAHL);
      if (anzahl != null && anzahl == 0)
      {
        continue;
      }
      String klassenKey = key(
          zeile.getAttribute(AbstractSaldoControl.BUCHUNGSKLASSE_ID));
      String klassenName = text(
          zeile.getAttribute(AbstractSaldoControl.BUCHUNGSKLASSE_TEXT));
      String artenKey = key(
          zeile.getAttribute(AbstractSaldoControl.BUCHUNGSART_ID));
      String artenName = text(
          zeile.getAttribute(AbstractSaldoControl.BUCHUNGSART_TEXT));
      daten.gruppenNamen.putIfAbsent(klassenKey, klassenName);
      daten.buchungsartNamen.computeIfAbsent(klassenKey,
          ignored -> new LinkedHashMap<>()).putIfAbsent(artenKey, artenName);
      Werte werte = daten.werte.computeIfAbsent(klassenKey,
          ignored -> new LinkedHashMap<>()).computeIfAbsent(artenKey,
              ignored -> new Werte());
      werte.add(Kennzahl.EINNAHMEN,
          zeile.getBigDecimal(AbstractSaldoControl.EINNAHMEN));
      werte.add(Kennzahl.AUSGABEN,
          zeile.getBigDecimal(AbstractSaldoControl.AUSGABEN));
      werte.add(Kennzahl.UMBUCHUNGEN,
          zeile.getBigDecimal(AbstractSaldoControl.UMBUCHUNGEN));
    }
    return daten;
  }

  private String key(Object value)
  {
    return value == null ? "__nicht_zugeordnet__" : value.toString();
  }

  private String text(Object value)
  {
    return value == null || value.toString().isBlank()
        ? "Nicht zugeordnet" : value.toString();
  }

  private Aggregat gruppiere(List<PseudoDBObject> zeilen, boolean projekt)
      throws RemoteException
  {
    Aggregat aggregat = new Aggregat();
    String idFeld = projekt ? AbstractSaldoControl.PROJEKT_ID
        : AbstractSaldoControl.BUCHUNGSART_ID;
    String nameFeld = projekt ? AbstractSaldoControl.PROJEKT
        : AbstractSaldoControl.BUCHUNGSART_TEXT;
    for (PseudoDBObject zeile : zeilen)
    {
      if (!Integer.valueOf(AbstractSaldoControl.ART_DETAIL)
          .equals(zeile.getInteger(AbstractSaldoControl.ART)))
      {
        continue;
      }
      Integer anzahl = zeile.getInteger(AbstractSaldoControl.ANZAHL);
      if (anzahl != null && anzahl == 0)
      {
        continue;
      }
      Object id = zeile.getAttribute(idFeld);
      Object name = zeile.getAttribute(nameFeld);
      String key = id == null ? "__nicht_zugeordnet__" : id.toString();
      String text = name == null || name.toString().isBlank()
          ? "Nicht zugeordnet" : name.toString();
      aggregat.namen.putIfAbsent(key, text);
      Werte werte = aggregat.werte.computeIfAbsent(key, ignored -> new Werte());
      werte.add(Kennzahl.EINNAHMEN,
          zeile.getBigDecimal(AbstractSaldoControl.EINNAHMEN));
      werte.add(Kennzahl.AUSGABEN,
          zeile.getBigDecimal(AbstractSaldoControl.AUSGABEN));
      werte.add(Kennzahl.UMBUCHUNGEN,
          zeile.getBigDecimal(AbstractSaldoControl.UMBUCHUNGEN));
    }
    return aggregat;
  }

  private BigDecimal[] gesamtwerte(List<PseudoDBObject> zeilen)
      throws RemoteException
  {
    BigDecimal einnahmen = BigDecimal.ZERO;
    BigDecimal ausgaben = BigDecimal.ZERO;
    BigDecimal saldo = BigDecimal.ZERO;
    for (PseudoDBObject zeile : zeilen)
    {
      Integer art = zeile.getInteger(AbstractSaldoControl.ART);
      if (Integer.valueOf(AbstractSaldoControl.ART_GESAMTSALDOFOOTER)
          .equals(art))
      {
        einnahmen = nullToZero(
            zeile.getBigDecimal(AbstractSaldoControl.EINNAHMEN));
        ausgaben = nullToZero(
            zeile.getBigDecimal(AbstractSaldoControl.AUSGABEN));
      }
      else if (Integer.valueOf(AbstractSaldoControl.ART_GESAMTGEWINNVERLUST)
          .equals(art))
      {
        saldo = nullToZero(
            zeile.getBigDecimal(AbstractSaldoControl.EINNAHMEN));
      }
    }
    return new BigDecimal[] { einnahmen, ausgaben, saldo };
  }

  private BigDecimal nullToZero(BigDecimal wert)
  {
    return wert == null ? BigDecimal.ZERO : wert;
  }

  private static class Aggregat
  {
    private final Map<String, String> namen = new LinkedHashMap<>();
    private final Map<String, Werte> werte = new LinkedHashMap<>();
  }

  private static class BuchungsklassenDaten
  {
    private final Map<String, String> gruppenNamen = new LinkedHashMap<>();
    private final Map<String, Map<String, String>> buchungsartNamen =
        new LinkedHashMap<>();
    private final Map<String, Map<String, Werte>> werte = new LinkedHashMap<>();
  }

  private static class SaldoPeriodenControl extends BuchungsklasseSaldoControl
  {
    private final DateLabel von;
    private final DateLabel bis;

    SaldoPeriodenControl(AbstractView view, Geschaeftsjahr jahr)
        throws RemoteException
    {
      super(view);
      von = new DateLabel(jahr.getBeginnGeschaeftsjahr());
      bis = new DateLabel(jahr.getEndeGeschaeftsjahr());
    }

    @Override
    public DateLabel getDatumvon()
    {
      return von;
    }

    @Override
    public DateLabel getDatumbis()
    {
      return bis;
    }
  }

  private static class ProjektPeriodenControl extends ProjektSaldoControl
  {
    private final DateLabel von;
    private final DateLabel bis;
    private SelectInput keineProjektAuswahl;

    ProjektPeriodenControl(AbstractView view, Geschaeftsjahr jahr)
        throws RemoteException
    {
      super(view);
      von = new DateLabel(jahr.getBeginnGeschaeftsjahr());
      bis = new DateLabel(jahr.getEndeGeschaeftsjahr());
    }

    @Override
    public DateLabel getDatumvon()
    {
      return von;
    }

    @Override
    public DateLabel getDatumbis()
    {
      return bis;
    }

    @Override
    public SelectInput getProjekt()
    {
      if (keineProjektAuswahl == null)
      {
        keineProjektAuswahl = new SelectInput(List.of(), null);
      }
      return keineProjektAuswahl;
    }
  }
}
