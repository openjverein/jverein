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
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.io.JahresvergleichDaten;
import de.jost_net.JVerein.io.JahresvergleichDaten.Abschnitt;
import de.jost_net.JVerein.io.JahresvergleichDaten.Kennzahl;
import de.jost_net.JVerein.io.JahresvergleichDaten.Werte;
import de.jost_net.JVerein.io.JahresvergleichDaten.Zeilentyp;
import de.jost_net.JVerein.io.JahresvergleichPDF;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.server.JahresvergleichService;
import de.jost_net.JVerein.server.PseudoDBObject;
import de.jost_net.JVerein.util.Geschaeftsjahr;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.formatter.CurrencyFormatter;
import de.willuhn.jameica.gui.input.CheckboxInput;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.jameica.gui.parts.Button;
import de.willuhn.jameica.gui.parts.Column;
import de.willuhn.jameica.gui.util.Color;
import de.willuhn.jameica.gui.util.Font;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

/** Erstellt den Vergleich des aktuellen Geschäftsjahrs mit seinem Vorgänger. */
public class JahresvergleichControl
{
  private final AbstractView view;

  private Geschaeftsjahr aktuellesJahr;

  private Geschaeftsjahr vorjahr;

  private SelectInput aktuellesJahrInput;
  private SelectInput vorjahrInput;

  private TextInput zeitraumAktuellInput;
  private TextInput zeitraumVorjahrInput;

  private JVereinTablePart vergleichTablePart;

  private List<Integer> geschaeftsjahre;

  private CheckboxInput gesamtUebersichtInput;
  private CheckboxInput buchungsartenvergleichInput;
  private CheckboxInput projektvergleichInput;

  public JahresvergleichControl(AbstractView view)
  {
    this.view = view;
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

  public Button getPDFButton()
  {
    return new Button("PDF", context -> exportPDF(), null, false,
        "file-pdf.png");
  }

  public SelectInput getAktuellesJahrInput() throws Exception
  {
    initInputs();
    return aktuellesJahrInput;
  }

  public SelectInput getVorjahrInput() throws Exception
  {
    initInputs();
    return vorjahrInput;
  }

  public TextInput getZeitraumAktuellInput() throws Exception
  {
    initInputs();
    return zeitraumAktuellInput;
  }

  public TextInput getZeitraumVorjahrInput() throws Exception
  {
    initInputs();
    return zeitraumVorjahrInput;
  }

  public CheckboxInput getGesamtUebersichtInput() throws Exception
  {
    initInputs();
    return gesamtUebersichtInput;
  }

  public CheckboxInput getBuchungsartenvergleichInput() throws Exception
  {
    initInputs();
    return buchungsartenvergleichInput;
  }

  public CheckboxInput getProjektvergleichInput() throws Exception
  {
    initInputs();
    return projektvergleichInput;
  }

  public JVereinTablePart getVergleichTablePart() throws Exception
  {
    initInputs();
    if (vergleichTablePart == null)
    {
      vergleichTablePart = new JVereinTablePart(new ArrayList<>(), null)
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
      vergleichTablePart.addColumn("Position", "position");
      vergleichTablePart.addColumn("Aktuell", "aktuell",
          new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT), false,
          Column.ALIGN_RIGHT);
      vergleichTablePart.addColumn("Vorjahr", "vorjahr",
          new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT), false,
          Column.ALIGN_RIGHT);
      vergleichTablePart.addColumn("Veränderung", "veraenderung",
          new CurrencyFormatter("", Einstellungen.BIGDECIMALFORMAT), false,
          Column.ALIGN_RIGHT);
      vergleichTablePart.addColumn("Veränderung %", "veraenderungProzent");
      vergleichTablePart.setFormatter(item -> {
        try
        {
          PseudoDBObject zeile = (PseudoDBObject) item.getData();
          Zeilentyp typ = (Zeilentyp) zeile.getAttribute("zeilentyp");
          Abschnitt abschnitt = (Abschnitt) zeile.getAttribute("abschnitt");
          Kennzahl kennzahl = (Kennzahl) zeile.getAttribute("kennzahl");
          boolean kapitel = Boolean.TRUE
              .equals(zeile.getAttribute("kapitel"));
          if (kapitel || typ == Zeilentyp.GRUPPENKOPF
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
      aktualisiereVergleichTablePart();
    }
    return vergleichTablePart;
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
    geschaeftsjahre = JahresvergleichService.getGeschaeftsjahre(
        getAktuellesJahr().getBeginnGeschaeftsjahrjahr());
    return geschaeftsjahre;
  }

  private void initInputs() throws Exception
  {
    if (aktuellesJahrInput != null)
    {
      return;
    }
    List<Integer> jahre = getGeschaeftsjahre();
    aktuellesJahrInput = new SelectInput(jahre, getAktuellesJahr()
        .getBeginnGeschaeftsjahrjahr());
    vorjahrInput = new SelectInput(jahre, getVorjahr()
        .getBeginnGeschaeftsjahrjahr());
    zeitraumAktuellInput = new TextInput(getZeitraumAktuell());
    zeitraumAktuellInput.disable();
    zeitraumVorjahrInput = new TextInput(getZeitraumVorjahr());
    zeitraumVorjahrInput.disable();
    gesamtUebersichtInput = new CheckboxInput(true);
    buchungsartenvergleichInput = new CheckboxInput(true);
    projektvergleichInput = new CheckboxInput(true);
    aktuellesJahrInput.addListener(e -> aktualisiereAnzeige());
    vorjahrInput.addListener(e -> aktualisiereAnzeige());
    gesamtUebersichtInput.addListener(e -> aktualisiereVergleichTablePart());
    buchungsartenvergleichInput
        .addListener(e -> aktualisiereVergleichTablePart());
    projektvergleichInput.addListener(e -> aktualisiereVergleichTablePart());
  }

  private void aktualisiereAnzeige()
  {
    try
    {
      zeitraumAktuellInput.setValue(getZeitraumAktuell());
      zeitraumVorjahrInput.setValue(getZeitraumVorjahr());
      aktualisiereVergleichTablePart();
    }
    catch (Exception e)
    {
      Logger.error("Fehler beim Aktualisieren des Jahresvergleichs.", e);
    }
  }

  private void aktualisiereVergleichTablePart()
  {
    if (vergleichTablePart == null)
    {
      return;
    }
    try
    {
      vergleichTablePart.removeAll();
      EnumSet<Abschnitt> abschnitte = getAusgewaehlteAbschnitte();
      if (abschnitte.isEmpty())
      {
        return;
      }
      JahresvergleichDaten daten = erstelleDaten(abschnitte);
      Abschnitt vorherigerAbschnitt = null;
      String vorherigesProjekt = null;
      boolean hatBuchungsklasse = false;
      for (Abschnitt abschnitt : Abschnitt.values())
      {
        if (!abschnitte.contains(abschnitt))
        {
          continue;
        }
        List<JahresvergleichDaten.Vergleichszeile> zeilen = daten
            .getZeilen(abschnitt);
        if (zeilen.isEmpty())
        {
          continue;
        }
        if (vorherigerAbschnitt != null)
        {
          vergleichTablePart.addItem(erstelleTrennzeile());
        }
        vergleichTablePart
            .addItem(erstelleKapitelUeberschrift(abschnitt));
        for (JahresvergleichDaten.Vergleichszeile zeile : zeilen)
        {
          if (abschnitt == Abschnitt.BUCHUNGSART
              && zeile.getTyp() == Zeilentyp.GRUPPENKOPF)
          {
            if (hatBuchungsklasse)
            {
              vergleichTablePart.addItem(erstelleTrennzeile());
            }
            hatBuchungsklasse = true;
          }
          if (abschnitt == Abschnitt.PROJEKT)
          {
            if (vorherigesProjekt != null
                && !vorherigesProjekt.equals(zeile.getName()))
            {
              vergleichTablePart.addItem(erstelleTrennzeile());
            }
            vorherigesProjekt = zeile.getName();
          }
          vergleichTablePart.addItem(erstelleVorschauZeile(abschnitt, zeile));
        }
        vorherigerAbschnitt = abschnitt;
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

  private PseudoDBObject erstelleKapitelUeberschrift(Abschnitt abschnitt)
      throws RemoteException
  {
    PseudoDBObject item = new PseudoDBObject();
    item.setAttribute("position", getAbschnittName(abschnitt));
    item.setAttribute("kapitel", Boolean.TRUE);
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
      String aktuellerZeitraum = getZeitraumAktuell();
      String vorherigerZeitraum = getZeitraumVorjahr();
      String subtitle = VorlageUtil
          .getName(VorlageTyp.JAHRESVERGLEICH_SUBTITEL)
          + ": " + aktuellerZeitraum + " gegenüber " + vorherigerZeitraum;
      SaldoPartExportDialog dialog = new SaldoPartExportDialog(
          new JahresvergleichPDF(daten, abschnitte),
          new ArrayList<>(), "Jahresvergleich.Export.", ExportArt.PDF,
          VorlageUtil.getName(VorlageTyp.JAHRESVERGLEICH_TITEL), subtitle,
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
