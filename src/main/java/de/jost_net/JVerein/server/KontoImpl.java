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
package de.jost_net.JVerein.server;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.DBTools.DBTransaction;
import de.jost_net.JVerein.keys.AfaMode;
import de.jost_net.JVerein.keys.Anlagenzweck;
import de.jost_net.JVerein.keys.BelegArt;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.Kontoart;
import de.jost_net.JVerein.rmi.AbstractBelegReferenz;
import de.jost_net.JVerein.rmi.Anfangsbestand;
import de.jost_net.JVerein.rmi.Beleg;
import de.jost_net.JVerein.rmi.BelegKonto;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Buchungsklasse;
import de.jost_net.JVerein.rmi.Konto;
import de.jost_net.JVerein.util.Datum;
import de.jost_net.JVerein.util.Geschaeftsjahr;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class KontoImpl extends AbstractBelegDBObjectImpl implements Konto
{

  private static final long serialVersionUID = 1L;

  public KontoImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return TABLE_NAME;
  }

  @Override
  public String getPrimaryAttribute()
  {
    return PRIMARY_ATTRIBUTE;
  }

  @Override
  protected void deleteCheck() throws ApplicationException
  {
    try
    {
      DBIterator<Buchung> it = Einstellungen.getDBService()
          .createList(Buchung.class);
      it.addFilter("konto = ?", new Object[] { getID() });
      it.setLimit(1);
      if (it.hasNext())
      {
        throw new ApplicationException(
            "Es existieren Buchungen auf diesem Konto.");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Konto kann nicht gelöscht werden. Siehe system log";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected void insertCheck() throws ApplicationException
  {
    plausi();
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    plausi();

    try
    {
      boolean isAbgeschlossen = isAbgeschlossen();
      String text = " kann nicht geändert werden, es gibt abgeschlossene Buchungen auf diesem Konto.";

      if (hasChanged(NUMMER) && isAbgeschlossen)
      {
        throw new ApplicationException("Nummer" + text);
      }
      if (hasChanged(BEZEICHNUNG) && isAbgeschlossen)
      {
        throw new ApplicationException("Bezeichnung" + text);
      }
      if (hasChanged(EROEFFNUNG) && isAbgeschlossen)
      {
        throw new ApplicationException("Eröffnungsdatum" + text);
      }
      if (hasChanged(KONTOART) && isAbgeschlossen)
      {
        throw new ApplicationException("Kontoart" + text);
      }
      if (hasChanged(ANLAGENART) && isAbgeschlossen)
      {
        throw new ApplicationException("Anlagen Buchungsart" + text);
      }
      if (hasChanged(ANLAGENKLASSE) && isAbgeschlossen)
      {
        throw new ApplicationException("Buchungsklasse" + text);
      }
      if (hasChanged(AFAART) && isAbgeschlossen)
      {
        throw new ApplicationException("Afa Buchungsart" + text);
      }
      if (hasChanged(NUTZUNGSDAUER) && isAbgeschlossen)
      {
        throw new ApplicationException("Nutzungsdauer" + text);
      }
      if (hasChanged(ZWECK) && isAbgeschlossen)
      {
        throw new ApplicationException("Anlagenzweck" + text);
      }
    }
    catch (RemoteException e)
    {
      throw new ApplicationException("Fehler beim Update Check", e);
    }
  }

  private void plausi() throws ApplicationException
  {
    try
    {
      if (getBezeichnung() == null || getBezeichnung().length() == 0)
      {
        throw new ApplicationException("Bitte Bezeichnung eingeben");
      }
      if (getBezeichnung().length() > 255)
      {
        throw new ApplicationException(
            "Maximale Länge der Bezeichnung: 255 Zeichen");
      }
      if (getNummer() == null || getNummer().length() == 0)
      {
        throw new ApplicationException("Bitte Nummer eingeben");
      }
      if (getEroeffnung() == null)
      {
        throw new ApplicationException("Bitte Eröffnungsdatum eingeben");
      }
      if (getKontoArt() == Kontoart.ANLAGE)
      {
        if (getBetrag() != null && getBetrag().signum() < 0)
        {
          throw new ApplicationException(
              "Wert der Anlage darf nicht negativ sein");
        }
        if (getAnlagenart() == null)
        {
          throw new ApplicationException("Bitte Anlagen Buchungsart eingeben");
        }
        if (getAfaart() == null)
        {
          throw new ApplicationException("Bitte AfA Buchungsart eingeben");
        }
        if (getBuchungsklasse() == null)
        {
          throw new ApplicationException(
              "Bitte Anlagen Buchungsklasse eingeben");
        }
        if (getAnlagenzweck() == null)
        {
          throw new ApplicationException("Bitte Anlagen Zweck auswählen");
        }
        if (getAfaMode() == null)
        {
          throw new ApplicationException("Bitte Afa Mode eingeben");
        }
        if (getAfaMode() != null && getAfaMode() == AfaMode.ANGEPASST)
        {
          if (getAfaStart() == null)
          {
            throw new ApplicationException("Bitte Afa Erstes Jahr eingeben");
          }
          if (getAfaDauer() == null)
          {
            throw new ApplicationException("Bitte Afa Folgejahre eingeben");
          }
        }
      }
      DBIterator<Konto> it = Einstellungen.getDBService()
          .createList(Konto.class);
      it.addFilter("nummer = ?", getNummer());
      if (getID() != null)
      {
        it.addFilter("id != ?", getID());
      }
      if (it.size() > 0)
      {
        throw new ApplicationException(
            "Konto mit dieser Nummer existiert bereits");
      }
    }
    catch (RemoteException e)
    {
      Logger.error("insert check of konto failed", e);
      throw new ApplicationException(
          "Konto kann nicht gespeichert werden. Siehe system log");
    }
  }

  /**
   * 
   * @param konto
   *          id des Kontos
   * @param datum
   * @return dibt den Kontostand am anfang des angegebenen Tages zurück, also
   *         ohne die Buchungen des angegebenen Tages
   * @throws RemoteException
   */
  public static BigDecimal getSaldo(Integer konto, Date datum)
      throws RemoteException
  {
    DBService service = Einstellungen.getDBService();

    // Suchen ob Anfangsstand vor dem Bereich.
    DBIterator<Anfangsbestand> it = service.createList(Anfangsbestand.class);
    it.addFilter("konto = ? ", konto);
    it.addFilter("datum <= ? ", datum);
    it.setOrder("ORDER BY datum DESC");
    it.setLimit(1);

    // Anfangsstand vor/an von Datum vorhanden.
    if (it.hasNext())
    {
      Anfangsbestand a = it.next();

      // Anfangsbestand = vorhandener Anfangsbestand + Umsätze bis "bis"
      ExtendedDBIterator<PseudoDBObject> summeIt = new ExtendedDBIterator<>(
          "buchung");
      summeIt.addColumn("sum(betrag) as summe");
      summeIt.addFilter("datum >= ?", a.getDatum());
      summeIt.addFilter("datum < ?", datum);
      summeIt.addFilter("konto = ?", konto);

      BigDecimal summe = BigDecimal.ZERO;
      if (summeIt.hasNext())
      {
        PseudoDBObject o = summeIt.next();
        if (o.getAttribute("summe") != null)
        {
          summe = o.getBigDecimal("summe");
        }
      }

      return a.getBetrag().add(summe);
    }

    // Suchen ob Anfangsstand im Suchbereich enthalten ist.
    it = service.createList(Anfangsbestand.class);
    it.addFilter("konto = ? ", konto);
    it.addFilter("datum >= ?", datum);
    it.setOrder("ORDER BY datum");
    it.setLimit(1);

    // Anfangsstand ist vorhanden und es gibt keinen Anfangsstand vorher
    // Dann muß das Konto im Bereich erzeugt worden sein oder es gibt keinen
    // früheren Anfangsstand. Dann zurückrechnen
    if (it.hasNext())
    {
      Anfangsbestand a = it.next();

      // Anfangsbestand = vorhandener Anfangsbestand - Umsätze davor.
      ExtendedDBIterator<PseudoDBObject> summeIt = new ExtendedDBIterator<>(
          "buchung");
      summeIt.addColumn("sum(betrag) as summe");
      summeIt.addFilter("datum >= ?", datum);
      summeIt.addFilter("datum <= ?", Datum.addTage(a.getDatum(), -1));
      summeIt.addFilter("konto = ?", konto);

      BigDecimal summe = BigDecimal.ZERO;
      PseudoDBObject o = summeIt.next();
      if (o.getAttribute("summe") != null)
      {
        summe = o.getBigDecimal("summe");
      }
      return a.getBetrag().add(summe);
    }
    return null;
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {
    return null;
  }

  @Override
  public String getNummer() throws RemoteException
  {
    return (String) getAttribute(NUMMER);
  }

  @Override
  public void setNummer(String nummer) throws RemoteException
  {
    setAttribute(NUMMER, nummer);
  }

  @Override
  public String getBezeichnung() throws RemoteException
  {
    return (String) getAttribute(BEZEICHNUNG);
  }

  @Override
  public void setBezeichnung(String bezeichnung) throws RemoteException
  {
    setAttribute(BEZEICHNUNG, bezeichnung);
  }

  @Override
  public Date getEroeffnung() throws RemoteException
  {
    return (Date) getAttribute(EROEFFNUNG);
  }

  @Override
  public void setEroeffnung(Date eroeffnungdatum) throws RemoteException
  {
    setAttribute(EROEFFNUNG, eroeffnungdatum);
  }

  @Override
  public Date getAufloesung() throws RemoteException
  {
    return (Date) getAttribute(AUFLOESUNG);
  }

  @Override
  public void setAufloesung(Date aufloesungsdatum) throws RemoteException
  {
    setAttribute(AUFLOESUNG, aufloesungsdatum);
  }

  @Override
  public Integer getHibiscusId() throws RemoteException
  {
    return (Integer) getAttribute(HIBISCUSID);
  }

  @Override
  public void setHibiscusId(Integer id) throws RemoteException
  {
    setAttribute(HIBISCUSID, id);
  }

  @Override
  public DBIterator<Konto> getKontenEinesJahres(Geschaeftsjahr gj)
      throws RemoteException
  {
    DBIterator<Konto> konten = Einstellungen.getDBService()
        .createList(Konto.class);
    konten.addFilter("(eroeffnung is null or eroeffnung <= ?)",
        new Object[] { gj.getEndeGeschaeftsjahr() });
    konten.addFilter("(aufloesung is null or aufloesung >= ? )",
        new Object[] { gj.getBeginnGeschaeftsjahr() });
    konten.setOrder("order by bezeichnung");
    return konten;
  }

  @Override
  public void delete() throws RemoteException, ApplicationException
  {
    super.delete();
    Cache.get(Konto.class, false).remove(this); // Aus Cache loeschen
  }

  @Override
  public void store() throws RemoteException, ApplicationException
  {
    super.store();
    Cache.get(Konto.class, false).put(this); // Cache aktualisieren
  }

  @Override
  public void insert() throws RemoteException, ApplicationException
  {
    try
    {
      DBTransaction.run(() -> {
        super.insert();

        // Bei neuem Konto Anfangsbestand anlegen
        if (getEroeffnung() != null)
        {
          Anfangsbestand ab = Einstellungen.getDBService()
              .createObject(Anfangsbestand.class, null);
          ab.setKonto(this);
          ab.setDatum(getEroeffnung());
          ab.setBetrag(BigDecimal.ZERO);
          ab.store();
          Logger.info("Anfangsbestand für neues Konto " + getBezeichnung()
              + " gespeichert");
        }
      });
    }
    catch (RemoteException | ApplicationException e)
    {
      throw e;
    }
    catch (Exception e)
    {
      throw new ApplicationException(
          "Fehler beim Speichern des Kontos: " + e.getMessage());
    }
  }

  @Override
  public Buchungsart getBuchungsart() throws RemoteException
  {
    Object l = (Object) super.getAttribute(BUCHUNGSART);
    if (l == null)
    {
      return null; // Keine Buchungsart zugeordnet
    }

    Cache cache = Cache.get(Buchungsart.class, true);
    return (Buchungsart) cache.get(l);
  }

  @Override
  public Long getBuchungsartId() throws RemoteException
  {
    return (Long) super.getAttribute(BUCHUNGSART);
  }

  @Override
  public void setBuchungsartId(Long buchungsartId) throws RemoteException
  {
    setAttribute(BUCHUNGSART, buchungsartId);
  }

  @Override
  public Kontoart getKontoArt() throws RemoteException
  {
    Integer tmp = (Integer) super.getAttribute(KONTOART);
    if (tmp == null)
    {
      return Kontoart.GELD;
    }
    else
    {
      return Kontoart.getByKey((int) super.getAttribute(KONTOART));
    }
  }

  @Override
  public void setKontoArt(Kontoart kontoart) throws RemoteException
  {
    setAttribute(KONTOART, kontoart.getKey());
  }

  @Override
  public Buchungsart getAnlagenart() throws RemoteException
  {
    Long l = (Long) super.getAttribute(ANLAGENART);
    if (l == null)
    {
      return null; // Keine Buchungsart zugeordnet
    }

    Cache cache = Cache.get(Buchungsart.class, true);
    return (Buchungsart) cache.get(l);
  }

  @Override
  public Long getAnlagenartId() throws RemoteException
  {
    return (Long) super.getAttribute(ANLAGENART);
  }

  @Override
  public void setAnlagenartId(Long anlagenartId) throws RemoteException
  {
    setAttribute(ANLAGENART, anlagenartId);
  }

  @Override
  public Buchungsklasse getBuchungsklasse() throws RemoteException
  {
    Object l = (Object) super.getAttribute(ANLAGENKLASSE);
    if (l == null)
    {
      return null; // Keine Buchungsklasse zugeordnet
    }

    Cache cache = Cache.get(Buchungsklasse.class, true);
    return (Buchungsklasse) cache.get(l);
  }

  @Override
  public Long getBuchungsklasseId() throws RemoteException
  {
    return (Long) super.getAttribute(ANLAGENKLASSE);
  }

  @Override
  public void setBuchungsklasseId(Long anlagenklasseId) throws RemoteException
  {
    setAttribute(ANLAGENKLASSE, anlagenklasseId);
  }

  @Override
  public Buchungsart getAfaart() throws RemoteException
  {
    Long l = (Long) super.getAttribute(AFAART);
    if (l == null)
    {
      return null; // Keine Buchungsart zugeordnet
    }

    Cache cache = Cache.get(Buchungsart.class, true);
    return (Buchungsart) cache.get(l);
  }

  @Override
  public Long getAfaartId() throws RemoteException
  {
    return (Long) super.getAttribute(AFAART);
  }

  @Override
  public void setAfaartId(Long afaartId) throws RemoteException
  {
    setAttribute(AFAART, afaartId);
  }

  @Override
  public Integer getNutzungsdauer() throws RemoteException
  {
    return (Integer) getAttribute(NUTZUNGSDAUER);
  }

  @Override
  public void setNutzungsdauer(Integer nutzungsdauer) throws RemoteException
  {
    setAttribute(NUTZUNGSDAUER, nutzungsdauer);
  }

  @Override
  public BigDecimal getBetrag() throws RemoteException
  {
    return (BigDecimal) getAttribute(BETRAG);
  }

  @Override
  public void setBetrag(BigDecimal d) throws RemoteException
  {
    setAttribute(BETRAG, d);
  }

  @Override
  public String getKommentar() throws RemoteException
  {
    return (String) getAttribute(KOMMENTAR);
  }

  @Override
  public void setKommentar(String kommentar) throws RemoteException
  {
    setAttribute(KOMMENTAR, kommentar);
  }

  @Override
  public Date getAnschaffung() throws RemoteException
  {
    return (Date) getAttribute(ANSCHAFFUNG);
  }

  @Override
  public void setAnschaffung(Date anschaffung) throws RemoteException
  {
    setAttribute(ANSCHAFFUNG, anschaffung);
  }

  @Override
  public BigDecimal getAfaStart() throws RemoteException
  {
    return (BigDecimal) getAttribute(AFASTART);
  }

  @Override
  public void setAfaStart(BigDecimal afastart) throws RemoteException
  {
    setAttribute(AFASTART, afastart);
  }

  @Override
  public BigDecimal getAfaDauer() throws RemoteException
  {
    return (BigDecimal) getAttribute(AFADAUER);
  }

  @Override
  public void setAfaDauer(BigDecimal afadauer) throws RemoteException
  {
    setAttribute(AFADAUER, afadauer);
  }

  @Override
  public BigDecimal getAfaRestwert() throws RemoteException
  {
    return (BigDecimal) getAttribute(AFARESTWERT);
  }

  @Override
  public void setAfaRestwert(BigDecimal afarestwert) throws RemoteException
  {
    setAttribute(AFARESTWERT, afarestwert);
  }

  @Override
  public Integer getAfaMode() throws RemoteException
  {
    return (Integer) super.getAttribute(AFAMODE);
  }

  @Override
  public void setAfaMode(Integer afamode) throws RemoteException
  {
    setAttribute(AFAMODE, afamode);
  }

  @Override
  public BigDecimal getSaldo() throws RemoteException
  {
    BigDecimal saldo = BigDecimal.ZERO;
    Date datum = null;
    // Suchen ob Anfangsstand im Suchbereich enthalten ist
    DBService service = Einstellungen.getDBService();
    DBIterator<Anfangsbestand> anf = service.createList(Anfangsbestand.class);
    anf.addFilter("konto = ? ", getID());
    anf.setOrder("ORDER BY datum desc");
    if (anf != null && anf.hasNext())
    {
      Anfangsbestand anfang = anf.next();
      saldo = anfang.getBetrag();
      datum = anfang.getDatum();
    }

    ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>("buchung");
    it.addFilter("konto = ?", getID());
    if (datum != null)
    {
      it.addFilter("datum >= ?", datum);
    }
    it.addColumn("sum(buchung.betrag) as summe");
    PseudoDBObject o = it.next();
    if (o != null && o.getBigDecimal("summe") != null)
    {
      saldo = saldo.add(o.getBigDecimal("summe"));
    }
    return saldo;
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    switch (fieldName)
    {
      case "buchungsart":
        return getBuchungsart();
      case "document":
      {
        DBIterator<Beleg> list = getBelegList();
        return list.size() > 0 ? list.size() : null;
      }
      case "belegnummern":
      {
        DBIterator<Beleg> list = getBelegList();
        StringBuilder sb = new StringBuilder();
        boolean first = true;
        while (list.hasNext())
        {
          if (!first)
          {
            sb.append(", ");
          }
          first = false;
          sb.append(list.next().getBelegnummer());
        }
        return sb.toString();
      }
      case "buchungsklasse":
        return getBuchungsklasse();
      case "anlagenart":
        return getAnlagenart();
      case "afaart":
        return getAfaart();
      case "zweck":
        return getAnlagenzweck().toString();
      case "afamode":
        return AfaMode.get(getAfaMode());
      default:
        return super.getAttribute(fieldName);
    }
  }

  @Override
  public Anlagenzweck getAnlagenzweck() throws RemoteException
  {
    return Anlagenzweck.getByKey((int) super.getAttribute("zweck"));
  }

  @Override
  public void setAnlagenzweck(Anlagenzweck zweck) throws RemoteException
  {
    setAttribute("zweck", zweck.getKey());
  }

  @Override
  public Object getAttributeDefault(String fieldName)
  {
    switch (fieldName)
    {
      case "kommentar":
        return "";
      case "zweck":
        return Anlagenzweck.NUTZUNGSGEBUNDEN.getKey();
      case "hibiscusid":
        return -1;
      case "kontoart":
        return Kontoart.GELD.getKey();
      default:
        return null;
    }
  }

  @Override
  public String getObjektName()
  {
    return "Konto";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Konten";
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.BEZEICHNUNG, Filter.NUMMER, Filter.KONTOART,
        Filter.NUR_AKTIVE_KONTEN);
  }

  @Override
  public List<Konto> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    @SuppressWarnings("unchecked")
    DBIterator<Konto> konten = getList();
    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case KONTOART:
          konten.addFilter("kontoart = ?", ((Kontoart) value).getKey());
          break;
        case NUR_AKTIVE_KONTEN:
          if ((boolean) value)
          {
            konten.addFilter("(aufloesung IS NULL OR aufloesung > ?)",
                new Date());
          }
          break;
        case BEZEICHNUNG:
          konten.addFilter("(lower(bezeichnung) like ?)",
              "%" + ((String) value).toLowerCase() + "%");
          break;
        case NUMMER:
          konten.addFilter("(lower(nummer) like ?)",
              "%" + ((String) value).toLowerCase() + "%");
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    konten.setOrder("ORDER BY nummer");
    return toList(konten);
  }

  @Override
  public boolean isAbgeschlossen() throws RemoteException
  {
    ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>("buchung");
    it.addColumn("buchung.id");
    it.setLimit(1);
    it.join("jahresabschluss",
        "jahresabschluss.von <= buchung.datum and jahresabschluss.bis >= buchung.datum");
    it.addFilter("konto = ?", getID());
    return it.hasNext();
  }

  @Override
  public boolean hasAbschreibung() throws RemoteException
  {
    ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>("buchung");
    it.addColumn("buchung.id");
    it.setLimit(1);
    it.join("buchungsart", "buchungsart.id = buchung.buchungsart");
    it.addFilter("konto = ?", getID());
    it.addFilter("abschreibung IS TRUE");
    return it.hasNext();
  }

  @Override
  public BelegArt getBelegArt() throws RemoteException
  {
    return BelegArt.KONTO;
  }

  @Override
  protected Class<? extends AbstractBelegReferenz> getBelegReferenzClass()
  {
    return BelegKonto.class;
  }

  @Override
  protected String getBelegReferenzTableName() throws RemoteException
  {
    return "belegkonto";
  }
}
