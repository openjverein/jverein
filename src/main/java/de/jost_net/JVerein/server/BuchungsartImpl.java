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

import java.rmi.RemoteException;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.Map.Entry;
import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.keys.ArtBuchungsart;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.StatusBuchungsart;
import de.jost_net.JVerein.rmi.Beitragsgruppe;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.Buchungsklasse;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.rmi.SollbuchungPosition;
import de.jost_net.JVerein.rmi.Steuer;
import de.jost_net.JVerein.rmi.WirtschaftsplanItem;
import de.jost_net.JVerein.rmi.Zusatzbetrag;
import de.jost_net.JVerein.rmi.ZusatzbetragVorlage;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBService;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public class BuchungsartImpl extends AbstractJVereinDBObject<Buchungsart>
    implements Buchungsart
{

  private static final long serialVersionUID = 500102542884220658L;

  public BuchungsartImpl() throws RemoteException
  {
    super();
  }

  @Override
  protected String getTableName()
  {
    return "buchungsart";
  }

  @Override
  public String getPrimaryAttribute()
  {
    return "bezeichnung";
  }

  @Override
  protected void deleteCheck() throws ApplicationException
  {
    try
    {
      DBIterator<Buchung> it = Einstellungen.getDBService()
          .createList(Buchung.class);
      it.addFilter("buchungsart = ?", getID());
      it.setLimit(1);
      if (it.size() > 0)
      {
        throw new ApplicationException(
            "Es existieren Buchungen mit dieser Buchungsart.");
      }

      it = Einstellungen.getDBService().createList(Beitragsgruppe.class);
      it.addFilter("buchungsart = ?", getID());
      it.setLimit(1);
      if (it.size() > 0)
      {
        throw new ApplicationException(
            "Es existieren Beitragsgruppen mit dieser Buchungsart.");
      }

      it = Einstellungen.getDBService().createList(SollbuchungPosition.class);
      it.addFilter("buchungsart = ?", getID());
      it.setLimit(1);
      if (it.size() > 0)
      {
        throw new ApplicationException(
            "Es existieren Sollbuchungspositionen mit dieser Buchungsart.");
      }

      it = Einstellungen.getDBService().createList(Steuer.class);
      it.addFilter("buchungsart = ?", getID());
      it.setLimit(1);
      if (it.size() > 0)
      {
        throw new ApplicationException(
            "Es existieren Steuern mit dieser Buchungsart.");
      }

      it = Einstellungen.getDBService().createList(Zusatzbetrag.class);
      it.addFilter("buchungsart = ?", this.getID());
      it.setLimit(1);
      if (it.hasNext())
      {
        throw new ApplicationException(
            "Es gibt Zusatzbeträge mit dieser Buchungsart.");
      }

      it = Einstellungen.getDBService().createList(ZusatzbetragVorlage.class);
      it.addFilter("buchungsart = ?", this.getID());
      it.setLimit(1);
      if (it.hasNext())
      {
        throw new ApplicationException(
            "Es gibt Zusatzbetragvorlagen mit dieser Buchungsart.");
      }

      it = Einstellungen.getDBService().createList(WirtschaftsplanItem.class);
      it.addFilter("buchungsart = ?", this.getID());
      it.setLimit(1);
      if (it.hasNext())
      {
        throw new ApplicationException(
            "Es gibt Wirtschaftspläne mit dieser Buchungsart.");
      }

    }
    catch (RemoteException e)
    {
      String fehler = "Projekt kann nicht gespeichert werden. Siehe system log";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected void insertCheck() throws ApplicationException
  {
    try
    {
      if ((Boolean) getRegexp())
      {
        try
        {
          Pattern.compile((String) getSuchbegriff());
        }
        catch (PatternSyntaxException pse)
        {
          throw new ApplicationException(
              "Regulärer Ausdruck ungültig: " + pse.getDescription());
        }
      }
      if (getBezeichnung() == null || getBezeichnung().isEmpty())
      {
        throw new ApplicationException("Bitte Bezeichnung eingeben!");
      }
      if (getNummer().length() == 0)
      {
        throw new ApplicationException("Bitte Nummer eingeben!");
      }
      DBIterator<Buchungsart> artIt = Einstellungen.getDBService()
          .createList(Buchungsart.class);
      if (!this.isNewObject())
      {
        artIt.addFilter("id != ?", getID());
      }
      artIt.addFilter("nummer = ?", getNummer());
      if (artIt.hasNext())
      {
        throw new ApplicationException("Bitte eindeutige Nummer eingeben!");
      }
      if (getSteuer() != null
          && getSteuer().getBuchungsart().getArt() != getArt())
      {
        switch (getArt())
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
      if (getSteuer() != null && (getSpende() || getAbschreibung()))
      {
        throw new ApplicationException(
            "Bei Spenden und Abschreibungen ist keine Steuer möglich.");
      }

      if (getSteuer() != null && isSteuerBuchungsart())
      {
        throw new ApplicationException(
            "Steuerbuchungsart kann keine Steuer haben.");
      }
    }
    catch (RemoteException e)
    {
      String fehler = "Buchungsart kann nicht gespeichert werden. Siehe system log.";
      Logger.error(fehler, e);
      throw new ApplicationException(fehler);
    }
  }

  @Override
  protected void updateCheck() throws ApplicationException
  {
    insertCheck();
    try
    {
      boolean isAbgeschlossen = isAbgeschlossen();

      if (hasChanged("nummer") && isAbgeschlossen)
      {
        throw new ApplicationException(
            "Nummer kann nicht geändert werden, es gibt abgeschlossene Buchungen mit dieser Buchungsart.");
      }

      if (hasChanged("bezeichnung") && isAbgeschlossen)
      {
        throw new ApplicationException(
            "Bezeichnung kann nicht geändert werden, es gibt abgeschlossene Buchungen mit dieser Buchungsart.");
      }

      if (hasChanged("art") && isAbgeschlossen)
      {
        throw new ApplicationException(
            "Art kann nicht geändert werden, es gibt abgeschlossene Buchungen mit dieser Buchungsart.");
      }

      if (hasChanged("buchungsklasse") && isAbgeschlossen)
      {
        throw new ApplicationException(
            "Buchungsklasse kann nicht geändert werden, es gibt abgeschlossene Buchungen mit dieser Buchungsart.");
      }

      if (hasChanged("abschreibung") && isAbgeschlossen)
      {
        throw new ApplicationException(
            "Abschreibung kann nicht geändert werden, es gibt abgeschlossene Buchungen mit dieser Buchungsart.");
      }

      if (hasChanged("steuer")
          && !(Boolean) Einstellungen.getEinstellung(Property.STEUERINBUCHUNG))
      {
        if (isAbgeschlossen)
        {
          throw new ApplicationException(
              "Steuer kann nicht geändert werden, es gibt abgeschlossene Buchungen mit dieser Buchungsart.");
        }

        // Prüfen ob es eine Rechnung mit dieser Buchungsart gibt
        ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>(
            Sollbuchung.TABLE_NAME);
        it.addColumn(Sollbuchung.TABLE_NAME_ID);
        it.setLimit(1);

        it.join("sollbuchungposition",
            "sollbuchungposition.sollbuchung = " + Sollbuchung.TABLE_NAME_ID);
        it.addFilter("rechnung is not null");
        it.join("buchungsart",
            "buchungsart.id = sollbuchungposition.buchungsart");
        it.addFilter("buchungsart.id = ?", getID());
        if (it.hasNext())
        {
          throw new ApplicationException(
              "Steuer kann nicht geändert werden, es existieren Rechnungen mit dieser Buchungsart.");
        }
      }
    }
    catch (RemoteException e)
    {
      throw new ApplicationException("Fehler beim Update Check", e);
    }
  }

  @Override
  protected Class<?> getForeignObject(String arg0)
  {
    return null;
  }

  @Override
  public Steuer getSteuer() throws RemoteException
  {
    Object l = (Object) super.getAttribute("steuer");
    if (l == null)
    {
      return null;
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
    super.setAttribute("steuer", steuer);
  }

  @Override
  public void setSteuerId(Integer id) throws RemoteException
  {
    super.setAttribute("steuer", id);
  }

  @Override
  public String getBezeichnung() throws RemoteException
  {
    return (String) getAttribute("bezeichnung");
  }

  @Override
  public void setBezeichnung(String bezeichnung) throws RemoteException
  {
    setAttribute("bezeichnung", bezeichnung);
  }

  @Override
  public String getNummer() throws RemoteException
  {
    String nummer = (String) getAttribute("nummer");
    if (nummer == null)
      return "";
    return nummer;
  }

  @Override
  public void setNummer(String i) throws RemoteException
  {
    setAttribute("nummer", i);
  }

  @Override
  public int getArt() throws RemoteException
  {
    Integer i = (Integer) getAttribute("art");
    if (i == null)
    {
      return 0;
    }
    return i.intValue();
  }

  @Override
  public void setArt(int art) throws RemoteException
  {
    setAttribute("art", art);
  }

  @Override
  public int getStatus() throws RemoteException
  {
    return (Integer) getAttribute("status");
  }

  @Override
  public void setStatus(int status) throws RemoteException
  {
    setAttribute("status", status);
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
  public Boolean getSpende() throws RemoteException
  {
    return Util.getBoolean(getAttribute("spende"));
  }

  @Override
  public void setSpende(Boolean spende) throws RemoteException
  {
    setAttribute("spende", Boolean.valueOf(spende));
  }

  @Override
  public String getSuchbegriff() throws RemoteException
  {
    return (String) getAttribute("suchbegriff");
  }

  @Override
  public void setRegexp(boolean regexp) throws RemoteException
  {
    setAttribute("regularexp", regexp);
  }

  @Override
  public boolean getRegexp() throws RemoteException
  {
    return (Boolean) getAttribute("regularexp");
  }

  @Override
  public void setSuchbegriff(String suchbegriff) throws RemoteException
  {
    setAttribute("suchbegriff", suchbegriff);
  }

  @Override
  public Boolean getAbschreibung() throws RemoteException
  {
    return Util.getBoolean(getAttribute("abschreibung"));
  }

  @Override
  public void setAbschreibung(Boolean abschreibung) throws RemoteException
  {
    setAttribute("abschreibung", abschreibung);
  }

  @Override
  public Object getAttribute(String fieldName) throws RemoteException
  {
    if (fieldName.equals("nrbezeichnung"))
    {
      return getNummer() + " - " + getBezeichnung();
    }
    else if (fieldName.equals("bezeichnungnr"))
    {
      return getBezeichnung() + " (" + getNummer() + ")";
    }
    else if (fieldName.equals("klasse-art-bez"))
    {
      Buchungsklasse klasse = getBuchungsklasse();
      StringBuilder stb = new StringBuilder(80);
      if (null != klasse)
        stb.append(klasse.getBezeichnung());
      stb.append(getArtCode());
      stb.append(getNummer());
      stb.append(" ");
      stb.append(getBezeichnung());
      return stb.toString();
    }
    else if (fieldName.equals("buchungsklasse"))
    {
      return getBuchungsklasse();
    }
    else if (fieldName.equals("steuer"))
    {
      return getSteuer();
    }
    else
    {
      return super.getAttribute(fieldName);
    }
  }

  private String getArtCode() throws RemoteException
  {
    switch (getArt())
    {
      case 0:
        return " + ";
      case 1:
        return " - ";
      case 2:
        return " T ";
      default:
        return "   ";
    }
  }

  @Override
  public void delete() throws RemoteException, ApplicationException
  {
    super.delete();
    Cache.get(Buchungsart.class, false).remove(this); // Aus Cache loeschen
  }

  @Override
  public void store() throws RemoteException, ApplicationException
  {
    super.store();
    Cache.get(Buchungsart.class, false).put(this); // Cache aktualisieren
  }

  @Override
  public Object getAttributeDefault(String fieldName)
  {
    switch (fieldName)
    {
      case "status":
        return StatusBuchungsart.ACTIVE;
      case "suchbegriff":
        return "";
      case "regularexp":
      case "spende":
      case "abschreibung":
        return false;
      default:
        return null;
    }
  }

  @Override
  public String getObjektName()
  {
    return "Buchungsart";
  }

  @Override
  public String getObjektNameMehrzahl()
  {
    return "Buchungsarten";
  }

  @Override
  public boolean isSteuerBuchungsart() throws RemoteException
  {
    ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>("steuer");
    it.addColumn("id");
    it.setLimit(1);
    it.addFilter("buchungsart = ?", getID());
    return it.hasNext();
  }

  @Override
  public boolean hasBuchungen() throws RemoteException
  {
    // TODO auch andere Tabellen prüfen?
    ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>("buchung");
    it.addColumn("id");
    it.setLimit(1);
    it.addFilter("buchungsart = ?", getID());
    // Alte Steuerbuchungen zählen nicht
    it.addFilter("dependencyid is NUll OR dependencyid = -1");
    return it.hasNext();
  }

  @Override
  public boolean isAbgeschlossen() throws RemoteException
  {
    // Prüfen ob es abgeschlossene Buchungen mit der Buchungsart gibt
    ExtendedDBIterator<PseudoDBObject> it = new ExtendedDBIterator<>("buchung");
    it.addColumn("buchung.id");
    it.setLimit(1);
    it.join("jahresabschluss",
        "jahresabschluss.von <= buchung.datum and jahresabschluss.bis >= buchung.datum");
    it.join("buchungsart", "buchungsart.id = buchung.buchungsart");
    it.addFilter("buchungsart.id = ?", getID());
    if (it.hasNext())
    {
      return true;
    }
    return false;
  }

  @Override
  public Set<Filter> getSupportedFilters()
  {
    Set<Filter> set = new HashSet<>();
    set.add(Filter.BEZEICHNUNG);
    set.add(Filter.NUMMER);
    set.add(Filter.BUCHUNGSKLASSE);
    set.add(Filter.BUCHUNGSARTART);
    set.add(Filter.OHNE_DEAKTIVIERT);
    return set;
  }

  @Override
  public DBIterator<Buchungsart> getList(Map<Filter, Object> filter)
      throws RemoteException, ApplicationException
  {
    DBService service = Einstellungen.getDBService();
    DBIterator<Buchungsart> buchungsarten = service
        .createList(Buchungsart.class);

    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();
      switch (entry.getKey())
      {
        case OHNE_DEAKTIVIERT:
          if ((Boolean) value)
          {
            buchungsarten.addFilter("status != ?", StatusBuchungsart.INACTIVE);
          }
          break;
        case NUMMER:
          buchungsarten.addFilter("nummer like ?",
              "%" + value.toString().toUpperCase() + "%");
          break;
        case BEZEICHNUNG:
          buchungsarten.addFilter("UPPER(bezeichnung) like ?",
              "%" + value.toString().toUpperCase() + "%");
          break;
        case BUCHUNGSARTART:
          buchungsarten.addFilter("art = ?", ((ArtBuchungsart) value).getKey());
          break;
        case BUCHUNGSKLASSE:
          buchungsarten.addFilter("buchungsklasse = ?",
              ((Buchungsklasse) value).getID());
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }
    buchungsarten.setOrder("ORDER BY nummer");
    return buchungsarten;
  }

  @Override
  public Class<Buchungsart> getType()
  {
    return Buchungsart.class;
  }
}
