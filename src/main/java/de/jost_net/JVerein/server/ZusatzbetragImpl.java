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
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.ArtBuchungsart;
import de.jost_net.JVerein.keys.Ausfuehrung;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.IntervallZusatzzahlung;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Buchungsklasse;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Steuer;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.jost_net.JVerein.util.Datum;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class ZusatzbetragImpl extends AbstractJVereinDBObject
    implements Zusatzbetrag, IMitglied, UnreadCounter, IBetrag
{

  private static final long serialVersionUID = 1L;

  public ZusatzbetragImpl() throws RemoteException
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
    return "id";
  }

  @Override
  protected void deleteCheck()
  {
    //
  }

  @Override
  protected void insertCheck() throws ApplicationException
  {
    try
    {
      if (getMitglied() == null)
      {
        throw new ApplicationException("Bitte Mitglied eingeben!");
      }
      if (getStartdatum() == null)
      {
        throw new ApplicationException("Bitte erste Fälligkeit eingeben!");
      }
      if (getFaelligkeit() == null)
      {
        throw new ApplicationException("Bitte nächste Fälligkeit eingeben!");
      }
      if (getIntervall() == null)
      {
        throw new ApplicationException("Bitte Intervall eingeben!");
      }
      if (getBuchungstext() == null || getBuchungstext().length() == 0)
      {
        throw new ApplicationException("Bitte Buchungstext eingeben!");
      }
      if (getEndedatum() != null)
      {
        if (!Datum.isImInterval(getStartdatum(), getEndedatum(),
            getIntervall()))
        {
          throw new ApplicationException("Endedatum liegt nicht im Intervall.");
        }
      }
      if (getFaelligkeit().getTime() < getStartdatum().getTime())
      {
        throw new ApplicationException(
            "Das Fälligkeitsdatum darf nicht vor dem Startdatum liegen.");
      }
      if (!Datum.isImInterval(getStartdatum(), getFaelligkeit(),
          getIntervall()))
      {
        throw new ApplicationException(
            "Nächste Fälligkeit liegt nicht im Intervall.");
      }
      if (getBetrag() == null)
      {
        throw new ApplicationException("Bitte Betrag eingeben!");
      }
      if (getZahlungsweg().getKey() == Zahlungsweg.BASISLASTSCHRIFT)
      {
        if (!getMitgliedzahltSelbst()
            && getMitglied().getAbweichenderZahlerID() != null)
        {
          Mitglied m = getMitglied().getAbweichenderZahler();
          if (m.getIban().length() == 0
              || m.getMandatDatum().equals(Einstellungen.NODATE))
          {
            throw new ApplicationException(
                "Beim abweichenden Zahler ist keine IBAN oder Mandatdatum hinterlegt.");
          }
        }
        else if (getMitglied().getIban().length() == 0
            || getMitglied().getMandatDatum().equals(Einstellungen.NODATE))
        {
          throw new ApplicationException(
              "Beim Mitglied ist keine IBAN oder Mandatdatum hinterlegt.");
        }
      }
      if ((Boolean) Einstellungen.getEinstellung(Property.STEUERINBUCHUNG))
      {
        if (getSteuer() != null && getBuchungsart() != null && getSteuer()
            .getBuchungsart().getArt() != getBuchungsart().getArt())
        {
          switch (getBuchungsart().getArt())
          {
            case ArtBuchungsart.AUSGABE:
              throw new ApplicationException(
                  "Umsatzsteuer statt Vorsteuer gewählt.");
            case ArtBuchungsart.EINNAHME:
              throw new ApplicationException(
                  "Vorsteuer statt Umsatzsteuer gewählt.");
            // Umbuchung ist bei Anlagebuchungen möglich,
            // Hier ist eine Vorsteuer (Kauf) und Umsatzsteuer (Verkauf) möglich
            case ArtBuchungsart.UMBUCHUNG:
              break;
          }
        }
        if (getSteuer() != null && getBuchungsart() != null
            && (getBuchungsart().getSpende()
                || getBuchungsart().getAbschreibung()))
        {
          throw new ApplicationException(
              "Bei Spenden und Abschreibungen ist keine Steuer möglich.");
        }
      }

      if (getBuchungsart() != null && getBuchungsart().isSteuerBuchungsart())
      {
        throw new ApplicationException(
            "Keine manuelle Buchung auf Steuerbuchungsart möglich.");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Zusatzbetrag kann nicht gespeichert werden. Siehe system log.";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    insertCheck();
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {
    return null;
  }

  @Override
  public Mitglied getMitglied() throws RemoteException
  {
    Object o = super.getAttribute(MITGLIED);
    if (o == null)
    {
      return null;
    }

    if (o instanceof Mitglied)
    {
      return (Mitglied) o;
    }

    Cache cache = Cache.get(Mitglied.class, true);
    return (Mitglied) cache.get(o);
  }

  @Override
  public void setMitglied(Integer mitglied) throws RemoteException
  {
    setAttribute(MITGLIED, mitglied);
  }

  @Override
  public Date getFaelligkeit() throws RemoteException
  {
    return (Date) getAttribute("faelligkeit");
  }

  @Override
  public void setFaelligkeit(Date faelligkeit) throws RemoteException
  {
    setAttribute("faelligkeit", faelligkeit);
  }

  @Override
  public String getBuchungstext() throws RemoteException
  {
    return (String) getAttribute("buchungstext");
  }

  @Override
  public void setBuchungstext(String buchungstext) throws RemoteException
  {
    setAttribute("buchungstext", buchungstext);
  }

  @Override
  public BigDecimal getBetrag() throws RemoteException
  {
    return (BigDecimal) getAttribute("betrag");
  }

  @Override
  public void setBetrag(BigDecimal d) throws RemoteException
  {
    setAttribute("betrag", d);
  }

  @Override
  public Date getAusfuehrung() throws RemoteException
  {
    return (Date) getAttribute("ausfuehrung");
  }

  @Override
  public Date getStartdatum() throws RemoteException
  {
    return (Date) getAttribute("startdatum");
  }

  @Override
  public void setStartdatum(Date value) throws RemoteException
  {
    setAttribute("startdatum", value);
  }

  @Override
  public Integer getIntervall() throws RemoteException
  {
    return (Integer) getAttribute("intervall");
  }

  @Override
  public String getIntervallText() throws RemoteException
  {
    return IntervallZusatzzahlung.get(getIntervall());
  }

  @Override
  public void setIntervall(Integer value) throws RemoteException
  {
    setAttribute("intervall", value);
  }

  @Override
  public Date getEndedatum() throws RemoteException
  {
    return (Date) getAttribute("endedatum");
  }

  @Override
  public void setEndedatum(Date value) throws RemoteException
  {
    setAttribute("endedatum", value);
  }

  @Override
  public void setAusfuehrung(Date ausfuehrung) throws RemoteException
  {
    setAttribute("ausfuehrung", ausfuehrung);
  }

  @Override
  public void setBuchungsart(Buchungsart buchungsart) throws RemoteException
  {
    setAttribute("buchungsart", buchungsart);
  }

  @Override
  public Buchungsart getBuchungsart() throws RemoteException
  {
    Object o = super.getAttribute(BUCHUNGSART);
    if (o == null)
    {
      return null;
    }

    if (o instanceof Buchungsart)
    {
      return (Buchungsart) o;
    }

    Cache cache = Cache.get(Buchungsart.class, true);
    return (Buchungsart) cache.get(o);
  }

  @Override
  public Long getBuchungsartId() throws RemoteException
  {
    return (Long) super.getAttribute(BUCHUNGSART);
  }

  @Override
  public Buchungsklasse getBuchungsklasse() throws RemoteException
  {
    Object l = (Object) super.getAttribute("buchungsklasse");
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
    return (Long) super.getAttribute("buchungsklasse");
  }

  @Override
  public void setBuchungsklasseId(Long buchungsklasseId) throws RemoteException
  {
    setAttribute("buchungsklasse", buchungsklasseId);
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    if (fieldName.equals("intervalltext"))
    {
      return getIntervallText();
    }
    if (fieldName.equals(MITGLIED))
    {
      return getMitglied();
    }
    if (fieldName.equals(BUCHUNGSART))
    {
      return getBuchungsart();
    }
    if (fieldName.equals("buchungsklasse"))
    {
      return getBuchungsklasse();
    }
    if (fieldName.equals("steuer"))
    {
      return getSteuer();
    }
    return super.getAttribute(fieldName);
  }

  @Override
  public boolean isAktiv(Date datum) throws RemoteException
  {
    if (!getMitglied().isAngemeldet(getFaelligkeit())
        && !(Boolean) Einstellungen
            .getEinstellung(Property.ZUSATZBETRAGAUSGETRETENE))
    {
      return false;
    }
    // Einmalige Ausführung
    if (getIntervall().intValue() == IntervallZusatzzahlung.KEIN)
    {
      // Ist das Ausführungsdatum gesetzt?
      if (getAusfuehrung() != null)
      {
        return false;
      }
      return (getFaelligkeit().getTime() <= datum.getTime());
    }

    // Wenn das Endedatum gesetzt ist und das Ausführungsdatum liegt hinter
    // dem Endedatum: nicht mehr ausführen
    if ((getEndedatum() != null
        && getFaelligkeit().getTime() >= getEndedatum().getTime())
        || getFaelligkeit().getTime() > datum.getTime())
    {
      return false;
    }
    return true;
  }

  @Override
  public void naechsteFaelligkeit() throws RemoteException
  {
    Date vorh = Datum.addInterval(getFaelligkeit(), getIntervall(),
        getStartdatum());
    if (vorh == null)
    {
      throw new RemoteException("Datum kann nicht weiter vorgesetzt werden");
    }
    else
    {
      setFaelligkeit(vorh);
    }

  }

  @Override
  public void vorherigeFaelligkeit() throws RemoteException
  {
    Date vorh = Datum.subtractInterval(getFaelligkeit(), getIntervall(),
        getStartdatum());
    if (vorh == null)
    {
      throw new RemoteException("Datum kann nicht weiter zurückgesetzt werden");
    }
    else
    {
      setFaelligkeit(vorh);
    }
  }

  @Override
  public Zahlungsweg getZahlungsweg() throws RemoteException
  {
    return new Zahlungsweg((Integer) getAttribute("zahlungsweg"));
  }

  @Override
  public void setZahlungsweg(Zahlungsweg zahlungsweg) throws RemoteException
  {
    if (zahlungsweg == null)
    {
      setAttribute("zahlungsweg", Zahlungsweg.STANDARD);
    }
    else
    {
      setAttribute("zahlungsweg", zahlungsweg.getKey());
    }
  }

  @Override
  public Steuer getSteuer() throws RemoteException
  {
    Object l = (Object) super.getAttribute("steuer");
    if (l == null)
    {
      return null; // Keine Steuer zugeordnet
    }

    if (l instanceof Steuer)
    {
      return (Steuer) l;
    }

    Cache cache = Cache.get(Steuer.class, true);
    return (Steuer) cache.get(l);
  }

  @Override
  public void setSteuer(Steuer steuer) throws RemoteException
  {
    setAttribute("steuer", steuer);
  }

  @Override
  public Object getAttributeDefault(String fieldName)
  {
    switch (fieldName)
    {
      case "zahlungsweg":
        return Zahlungsweg.STANDARD;
      case "intervall":
        return IntervallZusatzzahlung.KEIN;
      case "mitgliedzahltselbst":
        return false;
      default:
        return null;
    }
  }

  @Override
  public String getObjektName()
  {
    return "Zusatzbetrag";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Zusatzbeträge";
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    return Set.of(Filter.AUSFUEHRUNG, Filter.ENTHALTENER_TEXT,
        Filter.AUSFUEHRUNG_BIS, Filter.AUSFUEHRUNG_VON, Filter.MITGLIED_SELECT,
        Filter.BUCHUNGSART);
  }

  @Override
  public List<Zusatzbetrag> getList(Map<Filter, Object> filterMap)
      throws RemoteException, ApplicationException
  {
    @SuppressWarnings("unchecked")
    DBIterator<Zusatzbetrag> zusatzbetraege = getList();
    if (!(Boolean) Einstellungen
        .getEinstellung(Property.ZUSATZBETRAGAUSGETRETENE))
    {
      zusatzbetraege.join("mitglied");
      zusatzbetraege.addFilter(Zusatzbetrag.T_MITGLIED + " = mitglied.id");
      zusatzbetraege.addFilter(
          "(mitglied.eintritt is null or mitglied.eintritt <= faelligkeit)");
      zusatzbetraege.addFilter(
          "(mitglied.austritt is null or mitglied.austritt > faelligkeit)");
    }

    for (Entry<Filter, Object> entry : filterMap.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case AUSFUEHRUNG:
          switch ((Ausfuehrung) value)
          {
            case AKTIVE:
              String filter = "(intervall = ? AND ausfuehrung IS NULL OR ";
              filter += "intervall != ? AND (endedatum IS NULL OR faelligkeit < endedatum))";
              zusatzbetraege.addFilter(filter, IntervallZusatzzahlung.KEIN,
                  IntervallZusatzzahlung.KEIN);
              break;
            case UEBERFAELLIG:
              filter = "((intervall = ? AND ausfuehrung IS NULL AND faelligkeit < ?) OR ";
              filter += "(intervall != ? AND faelligkeit <= ? AND (endedatum IS NULL OR endedatum > faelligkeit)))";
              zusatzbetraege.addFilter(filter, IntervallZusatzzahlung.KEIN,
                  new Date(), IntervallZusatzzahlung.KEIN, new Date());
              break;
          }
          break;
        case ENTHALTENER_TEXT:
          zusatzbetraege.addFilter("(lower(buchungstext) like ?)",
              "%" + ((String) value).toLowerCase() + "%");
          break;
        case AUSFUEHRUNG_VON:
          zusatzbetraege.addFilter("ausfuehrung >= ?", value);
          break;
        case AUSFUEHRUNG_BIS:
          zusatzbetraege.addFilter("ausfuehrung <= ?", value);
          break;
        case MITGLIED_SELECT:
          zusatzbetraege.addFilter("mitglied.id = ?",
              ((Mitglied) value).getID());
          break;
        case BUCHUNGSART:
          Buchungsart buchungart = (Buchungsart) value;
          if (buchungart == null || buchungart.getNummer() == null
              || buchungart.getNummer().isEmpty())
          {
            zusatzbetraege.addFilter("buchungsart is null ");
          }
          else
          {
            zusatzbetraege.addFilter("buchungsart = ? ", buchungart.getID());
          }
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    zusatzbetraege.setOrder("ORDER BY ausfuehrung DESC, faelligkeit DESC");
    return toList(zusatzbetraege);
  }

  @Override
  public Class<Zusatzbetrag> getType()
  {
    return Zusatzbetrag.class;
  }

  @Override
  public int getUeberfaellig() throws RemoteException
  {
    ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>(
        getTableName());
    if (!(Boolean) Einstellungen
        .getEinstellung(Property.ZUSATZBETRAGAUSGETRETENE))
    {
      it.join("mitglied", "mitglied.id = " + getTableName() + ".mitglied");
      it.addFilter("mitglied.eintritt is null or mitglied.eintritt <= "
          + getTableName() + ".faelligkeit");
      it.addFilter("mitglied.austritt is null or mitglied.austritt > "
          + getTableName() + ".faelligkeit");
    }
    it.addFilter("(intervall = 0 and ausfuehrung is null and faelligkeit <= ?) "
        + "or (intervall != 0 and faelligkeit <= ? and (endedatum is null or endedatum > faelligkeit))",
        new Date(), new Date());
    it.addColumn("count(*) as sum");
    return it.next().getInteger("sum");
  }

  @Override
  public String getMenueID()
  {
    return "OpenJVerein.Mitglieder.Zusatzbeträge";
  }

  @Override
  public void setMitgliedzahltSelbst(boolean mitgliedzahltselbst)
      throws RemoteException
  {
    setAttribute("mitgliedzahltselbst", mitgliedzahltselbst);
  }

  @Override
  public boolean getMitgliedzahltSelbst() throws RemoteException
  {
    return Util.getBoolean(getAttribute("mitgliedzahltselbst"));
  }
}
