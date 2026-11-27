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

package de.jost_net.JVerein.io;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import com.itextpdf.text.DocumentException;
import com.itextpdf.text.Element;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.control.WirtschaftsplanNode;
import de.jost_net.JVerein.gui.dialogs.AbstractPartExportDialog;
import de.jost_net.JVerein.gui.formatter.BuchungsklasseFormatter;
import de.jost_net.JVerein.keys.BuchungsartSort;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.VorlageTyp;
import de.jost_net.JVerein.rmi.Buchungsklasse;
import de.jost_net.JVerein.rmi.Wirtschaftsplan;
import de.jost_net.JVerein.server.WirtschaftsplanImpl;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.jost_net.JVerein.util.VorlageUtil;
import de.willuhn.datasource.GenericIterator;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;
import de.willuhn.util.ProgressMonitor;

public class WirtschaftsplanExporterPDF implements Exporter
{
  // Liste der Pläne die Ist-Beträge haben
  private Set<Wirtschaftsplan> hatIst = new HashSet<>();

  private ExportLayoutParam params;

  @Override
  public String getName()
  {
    return "Wirtschaftsplan PDF-Export (nach Einnamen/Ausgaben gruppiert)";
  }

  @Override
  public IOFormat[] getIOFormats(Class<?> objectType)
  {
    if (!Wirtschaftsplan.class.isAssignableFrom(objectType))
    {
      return null;
    }
    IOFormat f = new IOFormat()
    {

      @Override
      public String getName()
      {
        return WirtschaftsplanExporterPDF.this.getName();
      }

      /**
       * @see de.willuhn.jameica.hbci.io.IOFormat#getFileExtensions()
       */
      @Override
      public String[] getFileExtensions()
      {
        return new String[] { "*.pdf" };
      }
    };
    return new IOFormat[] { f };
  }

  @Override
  public String getDateiname(Map<Filter, String> filterMap, Object[] objects,
      ExportOptionen optionen)
  {
    return VorlageUtil.getName(
        objects.length > 1 ? VorlageTyp.WIRTSCHAFTSPLAN_MEHRERE_DATEINAME
            : VorlageTyp.WIRTSCHAFTSPLAN_DATEINAME,
        objects[0]) + ".pdf";
  }

  @Override
  public void doExport(Object[] objects, Map<Filter, String> filterMap,
      File file, ExportLayoutParam params, ProgressMonitor monitor)
      throws RemoteException, ApplicationException, FileNotFoundException,
      DocumentException, IOException
  {
    Wirtschaftsplan[] wirtschaftsplaene = Arrays.stream(objects)
        .filter(Wirtschaftsplan.class::isInstance)
        .map(Wirtschaftsplan.class::cast).toArray(Wirtschaftsplan[]::new);

    this.params = params;
    FileOutputStream fos = new FileOutputStream(file);

    Reporter reporter = new Reporter(fos, params);

    // Header erstellen
    // Leider kann der Header kein Colspan, daher erst Soll/Ist anzeigen
    reporter.addHeaderColumn("Buchungsart/Posten", Element.ALIGN_CENTER, 150,
        params.getColorHeader(), params.getFontHeader());
    for (int i = 0; i < wirtschaftsplaene.length; i++)
    {
      reporter.addHeaderColumn("Soll", Element.ALIGN_CENTER, 50,
          params.getColorHeader(), params.getFontHeader());
      // Wenn es für diesen Plan noch keine Ist-Buchungen gab, spalte "Ist"
      // ausblenden. Oder wenn Ende noch in der Zukkunft und im Export Dialog
      // so ausgewählt.
      if ((params.getWirtschaftsplan_ist_anzeigen()
          || wirtschaftsplaene[i].getDatumBis().before(new Date()))
          && (wirtschaftsplaene[i].getIstEinnahme().signum() != 0
              || wirtschaftsplaene[i].getIstAusgabe().signum() != 0))
      {
        hatIst.add(wirtschaftsplaene[i]);
        reporter.addHeaderColumn("Ist", Element.ALIGN_CENTER, 50,
            params.getColorHeader(), params.getFontHeader());
      }
    }
    reporter.createHeader();

    // Unter-Header
    reporter.addColumn("", Element.ALIGN_CENTER, params.getColorHeader(),
        params.getFontHeader());
    for (Wirtschaftsplan plan : wirtschaftsplaene)
    {
      reporter.addColumn(
          plan.getBezeichung() + "\n"
              + new JVDateFormatTTMMJJJJ().format(plan.getDatumVon()) + "-"
              + new JVDateFormatTTMMJJJJ().format(plan.getDatumBis()),
          Element.ALIGN_CENTER, params.getColorHeader(), true,
          params.getFontHeader(), hatIst.contains(plan) ? 2 : 1);
    }

    DBIterator<Buchungsklasse> buchungsklasseIterator = Einstellungen
        .getDBService().createList(Buchungsklasse.class);
    switch ((Integer) Einstellungen.getEinstellung(Property.BUCHUNGSARTSORT))
    {
      case BuchungsartSort.NACH_NUMMER:
        buchungsklasseIterator.setOrder("Order by nummer is null, nummer");
        break;
      default:
        buchungsklasseIterator
            .setOrder("Order by bezeichnung is NULL, bezeichnung");
        break;
    }

    // Einnahmen
    reporter.addColumn("Einnahmen", Element.ALIGN_LEFT, params.getColorTable(),
        true, params.getFontNormal(), wirtschaftsplaene.length * 2 + 1);
    BigDecimal[][] summenEinnahmen = new BigDecimal[wirtschaftsplaene.length][2];
    while (buchungsklasseIterator.hasNext())
    {
      BigDecimal[][] s = addColumns(wirtschaftsplaene,
          buchungsklasseIterator.next(), reporter,
          WirtschaftsplanImpl.EINNAHME);
      // Gesamtsumme addieren
      if (s == null)
      {
        continue;
      }
      for (int i = 0; i < wirtschaftsplaene.length; i++)
      {
        summenEinnahmen[i][0] = (summenEinnahmen[i][0] == null ? BigDecimal.ZERO
            : summenEinnahmen[i][0]).add(s[i][0]);
        if (hatIst.contains(wirtschaftsplaene[i]))
        {
          summenEinnahmen[i][1] = (summenEinnahmen[i][1] == null
              ? BigDecimal.ZERO
              : summenEinnahmen[i][1]).add(s[i][1]);
        }
      }
    }
    // Summenzeile Einnahmen
    reporter.addColumn("Summe Einnahmen", Element.ALIGN_LEFT,
        params.getColorTable2(), params.getFontFett());
    int j = -1;
    for (BigDecimal[] sollist : summenEinnahmen)
    {
      j++;
      reporter.addColumn(sollist[0], params.getColorTable2(),
          params.getFontFett(), params.getNegativRot());
      if (hatIst.contains(wirtschaftsplaene[j]))
      {
        reporter.addColumn(sollist[1], params.getColorTable2(),
            params.getFontFett(), params.getNegativRot());
      }
    }
    reporter.addColumn(" ", Element.ALIGN_LEFT,
        wirtschaftsplaene.length * 2 + 1);

    // Ausgaben
    reporter.addColumn("Ausgaben", Element.ALIGN_LEFT, params.getColorTable(),
        true, params.getFontNormal(), wirtschaftsplaene.length * 2 + 1);
    buchungsklasseIterator.begin();
    BigDecimal[][] summenAusgaben = new BigDecimal[wirtschaftsplaene.length][2];
    while (buchungsklasseIterator.hasNext())
    {
      BigDecimal[][] s = addColumns(wirtschaftsplaene,
          buchungsklasseIterator.next(), reporter, WirtschaftsplanImpl.AUSGABE);
      // Gesamtsumme addieren
      if (s == null)
      {
        continue;
      }
      for (int i = 0; i < wirtschaftsplaene.length; i++)
      {
        summenAusgaben[i][0] = (summenAusgaben[i][0] == null ? BigDecimal.ZERO
            : summenAusgaben[i][0]).add(s[i][0]);
        if (hatIst.contains(wirtschaftsplaene[i]))
        {
          summenAusgaben[i][1] = (summenAusgaben[i][1] == null ? BigDecimal.ZERO
              : summenAusgaben[i][1]).add(s[i][1]);
        }
      }
    }
    // Summenzeile Ausgaben
    reporter.addColumn("Summe Ausgaben", Element.ALIGN_LEFT,
        params.getColorTable2(), params.getFontFett());
    int k = -1;
    for (BigDecimal[] sollist : summenAusgaben)
    {
      k++;
      reporter.addColumn(sollist[0], params.getColorTable2(),
          params.getFontFett(), params.getNegativRot());
      if (hatIst.contains(wirtschaftsplaene[k]))
      {
        reporter.addColumn(sollist[1], params.getColorTable2(),
            params.getFontFett(), params.getNegativRot());
      }
    }

    // Saldo
    reporter.addColumn(" ", Element.ALIGN_LEFT,
        wirtschaftsplaene.length * 2 + 1);
    reporter.addColumn("Saldo", Element.ALIGN_LEFT, params.getColorTable2(),
        params.getFontFett());
    for (int i = 0; i < summenAusgaben.length; i++)
    {
      reporter.addColumn(summenEinnahmen[i][0].add(summenAusgaben[i][0]),
          params.getColorTable2(), params.getFontFett(),
          params.getNegativRot());
      if (hatIst.contains(wirtschaftsplaene[i]))
      {
        reporter.addColumn(summenEinnahmen[i][1].add(summenAusgaben[i][1]),
            params.getColorTable2(), params.getFontFett(),
            params.getNegativRot());
      }
    }

    if ((Boolean) Einstellungen
        .getEinstellung(Einstellungen.Property.RUECKLAGENKONTEN))
    {
      // Ruecklagen
      reporter.addColumn(" ", Element.ALIGN_LEFT,
          wirtschaftsplaene.length * 2 + 1);
      reporter.addColumn("Rücklagen", Element.ALIGN_LEFT,
          params.getColorTable(), true, params.getFontNormal(),
          wirtschaftsplaene.length * 2 + 1);
      buchungsklasseIterator.begin();
      BigDecimal[][] summenRuecklagen = new BigDecimal[wirtschaftsplaene.length][2];
      while (buchungsklasseIterator.hasNext())
      {
        BigDecimal[][] s = addColumns(wirtschaftsplaene,
            buchungsklasseIterator.next(), reporter,
            WirtschaftsplanImpl.RUECKLAGE);
        // Gesamtsumme addieren
        if (s == null)
        {
          continue;
        }
        for (int i = 0; i < wirtschaftsplaene.length; i++)
        {
          summenRuecklagen[i][0] = (summenRuecklagen[i][0] == null
              ? BigDecimal.ZERO
              : summenRuecklagen[i][0]).add(s[i][0]);
          if (hatIst.contains(wirtschaftsplaene[i]))
          {
            summenRuecklagen[i][1] = (summenRuecklagen[i][1] == null
                ? BigDecimal.ZERO
                : summenRuecklagen[i][1]).add(s[i][1]);
          }
        }
      }
      // Summenzeile Ruecklagen
      reporter.addColumn("Summe Rücklagen", Element.ALIGN_LEFT,
          params.getColorTable2(), params.getFontFett());
      int l = -1;
      for (BigDecimal[] sollist : summenRuecklagen)
      {
        if (sollist[0] == null)
        {
          continue;
        }
        l++;
        reporter.addColumn(sollist[0], params.getColorTable2(),
            params.getFontFett(), params.getNegativRot());
        if (hatIst.contains(wirtschaftsplaene[l]))
        {
          reporter.addColumn(sollist[1], params.getColorTable2(),
              params.getFontFett(), params.getNegativRot());
        }
      }
    }

    reporter.closeTable();
    reporter.close();
    fos.close();
  }

  @SuppressWarnings("unchecked")
  private BigDecimal[][] addColumns(Wirtschaftsplan[] wirtschaftsplaene,
      Buchungsklasse klasse, Reporter reporter, int art) throws RemoteException
  {
    int n = 0;
    BigDecimal[][] summen = new BigDecimal[wirtschaftsplaene.length][2];
    final Boolean ohneBuchungsartUnterdruecken = (Boolean) Einstellungen
        .getEinstellung(Property.UNTERDRUECKUNGOHNEBUCHUNG);

    // Daten in Map sammeln
    // Map in der Form <Buchungsart, <Node,[Plan Nummer][Soll = 0|Ist = 1]>>
    HashMap<WirtschaftsplanNode, HashMap<String, BigDecimal[][]>> map = new HashMap<>();

    for (Wirtschaftsplan plan : wirtschaftsplaene)
    {
      WirtschaftsplanNode buchungsklasseNode = new WirtschaftsplanNode(klasse,
          art, plan);

      GenericIterator<WirtschaftsplanNode> children = buchungsklasseNode
          .getChildren();
      while (children.hasNext())
      {
        WirtschaftsplanNode buchungsartNode = children.next();

        // Bestehenden eintrag für den BuchungsartNode in der Map finden
        WirtschaftsplanNode key = buchungsartNode;
        for (WirtschaftsplanNode k : map.keySet())
        {
          if (k.getBuchungsart().equals(buchungsartNode.getBuchungsart()))
          {
            key = k;
          }
        }
        HashMap<String, BigDecimal[][]> entryMap = map.getOrDefault(key,
            new HashMap<>());

        // Buchungsart in der Map mit Node-Key '-'
        BigDecimal[][] entry = entryMap.getOrDefault("-",
            new BigDecimal[wirtschaftsplaene.length][2]);
        entry[n][0] = buchungsartNode.getSoll();
        entry[n][1] = buchungsartNode.getIst();

        entryMap.put("-", entry);

        GenericIterator<WirtschaftsplanNode> postenChilds = buchungsartNode
            .getChildren();
        while (postenChilds.hasNext())
        {
          WirtschaftsplanNode posten = postenChilds.next();

          String nodekey = (String) posten
              .getAttribute("buchungsklassebezeichnung");
          entry = entryMap.getOrDefault(nodekey,
              new BigDecimal[wirtschaftsplaene.length][2]);
          entry[n][0] = posten.getSoll();
          entry[n][1] = posten.getIst();

          entryMap.put(nodekey, entry);
        }
        map.put(key, entryMap);
      }
      summen[n][0] = buchungsklasseNode.getSoll();
      summen[n][1] = buchungsklasseNode.getIst();
      n++;
    }
    if (map.size() == 0)
    {
      return null;
    }

    reporter.addColumn(new BuchungsklasseFormatter().format(klasse),
        Element.ALIGN_LEFT, params.getColorTable(), true,
        params.getFontNormal(), wirtschaftsplaene.length * 2 + 1);

    // Spalten füllen
    // Buchungsarten
    map.entrySet().stream().sorted(Map.Entry
        .<WirtschaftsplanNode, HashMap<String, BigDecimal[][]>> comparingByKey())
        .forEach(buchungsartEntry -> {
          // Buchungsarten mit keinen Eintrag (außer Buchungsart) und Ist=0
          // überspringen
          if (ohneBuchungsartUnterdruecken
              && buchungsartEntry.getValue().size() == 1
              && buchungsartEntry.getKey().getIst().signum() == 0)
          {
            return;
          }

          // Posten
          buchungsartEntry.getValue().entrySet().stream()
              .sorted(Map.Entry.<String, BigDecimal[][]> comparingByKey())
              .forEach(postenEntry -> {
                try
                {
                  if ("-".equals(postenEntry.getKey()))
                  {
                    String text = (String) buchungsartEntry.getKey()
                        .getAttribute("buchungsklassebezeichnung");
                    reporter.addColumn(text, Element.ALIGN_LEFT,
                        params.getFontNormal());
                  }
                  else
                  {
                    // wenn es nur einen Posten gibt, abbrechen
                    if (buchungsartEntry.getValue().size() <= 2)
                    {
                      return;
                    }
                    reporter.addColumn("      " + postenEntry.getKey(),
                        Element.ALIGN_LEFT, params.getFontNormal());
                  }

                  BigDecimal[][] values = postenEntry.getValue();
                  int i = -1;
                  for (BigDecimal[] betrag : values)
                  {
                    i++;
                    reporter.addColumn(
                        betrag[0] == null ? BigDecimal.ZERO : betrag[0],
                        params.getColorTable2(), params.getFontNormal(),
                        params.getNegativRot());

                    if (hatIst.contains(wirtschaftsplaene[i]))
                    {
                      BigDecimal wert = null;
                      // Ist nur bei Buchungsart
                      if ("-".equals(postenEntry.getKey()))
                      {
                        wert = betrag[1] == null ? BigDecimal.ZERO : betrag[1];
                      }
                      reporter.addColumn(wert, params.getFontNormal(),
                          params.getNegativRot());
                    }
                  }
                }
                catch (RemoteException re)
                {
                  Logger.error("Fehler beim Wirtschaftsplan Export", re);
                }
              });
        });

    // Summenzeile
    reporter.addColumn("Summe " + new BuchungsklasseFormatter().format(klasse),
        Element.ALIGN_RIGHT, params.getColorTable2(), params.getFontFett());
    int j = -1;
    for (BigDecimal[] sollist : summen)
    {
      j++;
      reporter.addColumn(sollist[0], params.getColorTable2(),
          params.getFontFett(), params.getNegativRot());
      if (hatIst.contains(wirtschaftsplaene[j]))
      {
        reporter.addColumn(sollist[1], params.getColorTable2(),
            params.getFontFett(), params.getNegativRot());
      }
    }
    return summen;
  }

  @Override
  public String getTitle(Map<Filter, String> filterMap, Object[] objects,
      ExportOptionen optionen)
  {
    return VorlageUtil
        .getName(objects.length > 1 ? VorlageTyp.WIRTSCHAFTSPLAN_MEHRERE_TITEL
            : VorlageTyp.WIRTSCHAFTSPLAN_TITEL, objects[0]);
  }

  @Override
  public String getSubtitle(Map<Filter, String> filterMap, Object[] objects,
      ExportOptionen optionen)
  {
    return VorlageUtil.getName(
        objects.length > 1 ? VorlageTyp.WIRTSCHAFTSPLAN_MEHRERE_SUBTITEL
            : VorlageTyp.WIRTSCHAFTSPLAN_SUBTITEL,
        objects[0]);
  }

  @Override
  public boolean hasColortable2()
  {
    return true;
  }

  @Override
  public int getExportDialogOptions()
  {
    return AbstractPartExportDialog.OPTION_WIRSCHAFTSPALN_IST;
  }
}
