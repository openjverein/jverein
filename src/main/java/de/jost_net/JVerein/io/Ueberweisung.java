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
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.rmi.RemoteException;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.Map;
import java.util.Properties;

import org.kapott.hbci.GV.SepaUtil;
import org.kapott.hbci.GV.generators.ISEPAGenerator;
import org.kapott.hbci.GV.generators.SEPAGeneratorFactory;
import org.kapott.hbci.sepa.SepaVersion;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.Variable.AllgemeineMap;
import de.jost_net.JVerein.Variable.LastschriftMap;
import de.jost_net.JVerein.keys.UeberweisungAusgabe;
import de.jost_net.JVerein.rmi.Lastschrift;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.util.JVDateFormatDATETIME;
import de.jost_net.JVerein.util.StringTool;
import de.jost_net.OBanToo.SEPA.SEPAException;
import de.jost_net.OBanToo.StringLatin.Zeichen;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.jameica.hbci.HBCI;
import de.willuhn.jameica.hbci.HBCIProperties;
import de.willuhn.jameica.hbci.rmi.Konto;
import de.willuhn.jameica.hbci.rmi.SepaSammelUeberweisung;
import de.willuhn.jameica.hbci.rmi.SepaSammelUeberweisungBuchung;
import de.willuhn.jameica.system.Application;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class Ueberweisung
{
  private BigDecimal betrag = null;

  private SepaSammelUeberweisung hibiscusAuftrag = null;

  public Ueberweisung(BigDecimal betrag)
  {
    this.betrag = betrag;
  }

  /**
   * @return die Sammelüberweisung, die bei der Ausgabe an Hibiscus angelegt
   *         wurde, sonst null. Ist die Ausgabe gescheitert, kann sie
   *         unvollständig oder noch nicht gespeichert sein.
   */
  public SepaSammelUeberweisung getHibiscusAuftrag()
  {
    return hibiscusAuftrag;
  }

  public int write(ArrayList<Lastschrift> lastschriften, File file, Date faell,
      UeberweisungAusgabe ausgabe, String verwendungszweck) throws Exception
  {
    switch (ausgabe)
    {
      case SEPA_DATEI:
        return dateiausgabe(lastschriften, file, faell, ausgabe,
            verwendungszweck);

      case HIBISCUS:
        return hibiscusausgabe(lastschriften, file, faell, ausgabe,
            verwendungszweck);
    }
    return -1;
  }

  @SuppressWarnings("unchecked")
  private int dateiausgabe(ArrayList<Lastschrift> lastschriften, File file,
      Date faell, UeberweisungAusgabe ausgabe, String verwendungszweck)
      throws Exception
  {
    SepaVersion sepaVersion = SepaVersion
        .byURN((String) Einstellungen.getEinstellung(Property.CT1SEPAVERSION));
    Properties ls_properties = new Properties();
    ls_properties.setProperty("src.bic",
        (String) Einstellungen.getEinstellung(Property.BIC));
    ls_properties.setProperty("src.iban",
        (String) Einstellungen.getEinstellung(Property.IBAN));
    ls_properties.setProperty("src.name",
        ((String) Einstellungen.getEinstellung(Property.NAME)).toUpperCase());
    long epochtime = Calendar.getInstance().getTimeInMillis();
    String epochtime_string = Long.toString(epochtime);
    DateFormat ISO_DATE = new SimpleDateFormat(SepaUtil.DATE_FORMAT);
    ls_properties.setProperty("sepaid", epochtime_string);
    ls_properties.setProperty("pmtinfid", epochtime_string);
    ls_properties.setProperty("date", ISO_DATE.format(faell));
    ls_properties.setProperty("batchbook", "false");
    int counter = 0;
    for (Lastschrift ls : lastschriften)
    {
      ls_properties.setProperty(SepaUtil.insertIndex("dst.bic", counter),
          StringTool.trimToEmpty(ls.getBic()));
      ls_properties.setProperty(SepaUtil.insertIndex("dst.iban", counter),
          StringTool.trimToEmpty(ls.getIban()));
      if (ls.getMitglied() != null)
      {
        ls_properties.setProperty(SepaUtil.insertIndex("dst.name", counter),
            StringTool.trimToEmpty(ls.getMitglied()
                .getKontoinhaber(Mitglied.namenformat.KONTOINHABER)
                .toUpperCase()));
      }
      if (betrag != null)
      {
        ls_properties.setProperty(SepaUtil.insertIndex("btg.value", counter),
            betrag.toString());
      }
      else
      {
        ls_properties.setProperty(SepaUtil.insertIndex("btg.value", counter),
            ls.getBetrag().toString());
      }
      ls_properties.setProperty(SepaUtil.insertIndex("btg.curr", counter),
          HBCIProperties.CURRENCY_DEFAULT_DE);
      if (verwendungszweck != null)
      {
        ls_properties.setProperty(SepaUtil.insertIndex("usage", counter),
            StringTool.trimToEmpty(eval(ls, verwendungszweck)));
      }
      else
      {
        ls_properties.setProperty(SepaUtil.insertIndex("usage", counter),
            StringTool.trimToEmpty(ls.getVerwendungszweck()));
      }
      ls_properties.setProperty(SepaUtil.insertIndex("endtoendid", counter),
          "NOTPROVIDED");
      ls_properties.setProperty(SepaUtil.insertIndex("mandateid", counter),
          StringTool.trimToEmpty(ls.getMandatID()));
      if (ls.getMandatDatum() != null)
      {
        ls_properties.setProperty(
            SepaUtil.insertIndex("manddateofsig", counter),
            ISO_DATE.format(ls.getMandatDatum()));
      }
      counter += 1;
    }
    final OutputStream os = Files.newOutputStream(file.toPath());
    System.setProperty("sepa.pain.formatted", "true");
    ISEPAGenerator<Properties> sepagenerator = SEPAGeneratorFactory
        .get("UebSEPA", sepaVersion);
    sepagenerator.generate(ls_properties, os, true);
    os.close();
    return counter;
  }

  private int hibiscusausgabe(ArrayList<Lastschrift> lastschriften, File file,
      Date faell, UeberweisungAusgabe ct1ausgabe, String verwendungszweck)
      throws Exception
  {
    try
    {
      Konto hibk;
      // DB-Service holen
      DBService hibiscusService = (DBService) Application.getServiceFactory()
          .lookup(HBCI.class, "database");
      try
      {
        DBIterator<Konto> konten = hibiscusService.createList(Konto.class);
        konten.addFilter("iban = ?",
            (String) Einstellungen.getEinstellung(Property.IBAN));
        Logger.debug("Vereinskonto: "
            + (String) Einstellungen.getEinstellung(Property.IBAN));
        if (konten.hasNext())
        {
          hibk = (Konto) konten.next();
        }
        else
        {
          throw new RemoteException("Vereinskonto nicht in Hibiscus gefunden");
        }
      }
      catch (Exception e)
      {
        throw new RemoteException(e.getMessage());
      }
      SepaSammelUeberweisung sammelUeberweisung = (SepaSammelUeberweisung) hibiscusService
          .createObject(SepaSammelUeberweisung.class, null);
      hibiscusAuftrag = sammelUeberweisung;
      sammelUeberweisung.setKonto(hibk);
      sammelUeberweisung.setTermin(faell);
      sammelUeberweisung.setTerminUeberweisung(true);
      sammelUeberweisung.setBezeichnung(
          "Gutschrift vom " + new JVDateFormatDATETIME().format(new Date()));

      for (Lastschrift ls : lastschriften)
      {
        SepaSammelUeberweisungBuchung ue = sammelUeberweisung.createBuchung();

        if (betrag != null)
        {
          ue.setBetrag(betrag.doubleValue());
        }
        else
        {
          ue.setBetrag(ls.getBetrag().doubleValue());
        }
        ue.setGegenkontoBLZ(ls.getBic());
        ue.setGegenkontoNummer(ls.getIban());
        ue.setEndtoEndId(ls.getMandatID());
        if (ls.getMitglied() != null)
        {
          ue.setGegenkontoName(
              StringTool.getStringWithMaxLength(
                  Zeichen.convert(ls.getMitglied()
                      .getKontoinhaber(Mitglied.namenformat.KONTOINHABER)),
                  255));
        }
        if (verwendungszweck != null)
        {
          ue.setZweck(StringTool.getStringWithMaxLength(
              Zeichen.convert(eval(ls, verwendungszweck)), 140));
        }
        else
        {
          ue.setZweck(StringTool.getStringWithMaxLength(
              Zeichen.convert(ls.getVerwendungszweck()), 140));
        }
        ue.store();
      }
      sammelUeberweisung.store();
    }
    catch (RemoteException e)
    {
      throw new ApplicationException(e);
    }
    catch (SEPAException e)
    {
      throw new ApplicationException(e);
    }
    return 1;
  }

  private String eval(Lastschrift ls, String verwendungszweck)
      throws ApplicationException, RemoteException
  {
    Map<String, Object> map = new LastschriftMap().getMap(ls, null);
    map = new AllgemeineMap().getMap(map);
    return VelocityTool.eval(map, verwendungszweck).toUpperCase();
  }

}
