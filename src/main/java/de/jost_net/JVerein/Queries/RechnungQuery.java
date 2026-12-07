package de.jost_net.JVerein.Queries;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.keys.Differenz;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.MailAuswahl;
import de.jost_net.JVerein.keys.SuchVersand;
import de.jost_net.JVerein.keys.Zahlungsweg;
import de.jost_net.JVerein.rmi.Buchung;
import de.jost_net.JVerein.rmi.Rechnung;
import de.jost_net.JVerein.rmi.Sollbuchung;
import de.jost_net.JVerein.server.ExtendedDBIterator;
import de.jost_net.JVerein.server.PseudoDBObject;
import de.willuhn.datasource.pseudo.PseudoIterator;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.util.ApplicationException;

public class RechnungQuery
{
  private static final Set<Filter> SUPPORTED_FILTERS = Set.of(Filter.VERSAND,
      Filter.DATUM_VON, Filter.DATUM_BIS, Filter.NAME, Filter.MAIL,
      Filter.OHNE_ABBUCHER, Filter.DIFFERENZ, Filter.DIFFERENZ_LIMIT);

  private final Map<Filter, Object> filter;

  public RechnungQuery(Map<Filter, Object> filter)
  {
    this.filter = filter;
  }

  public static Set<Filter> getSupportedFilters()
  {
    return SUPPORTED_FILTERS;
  }

  @SuppressWarnings("unchecked")
  public List<Rechnung> get() throws RemoteException, ApplicationException
  {
    DBIterator<Rechnung> rechnungenIt = Einstellungen.getDBService()
        .createList(Rechnung.class);

    boolean joinMitglied = false;
    for (Entry<Filter, Object> entry : filter.entrySet())
    {
      Object value = entry.getValue();

      switch (entry.getKey())
      {
        case VERSAND:
          switch ((SuchVersand) value)
          {
            case VERSAND:
              rechnungenIt.addFilter("rechnung.versanddatum IS NOT NULL");
              break;
            case NICHT_VERSAND:
              rechnungenIt.addFilter("rechnung.versanddatum IS NULL");
              break;
          }
          break;
        case DATUM_VON:
          rechnungenIt.addFilter("rechnung.datum >= ? ", value);
          break;
        case DATUM_BIS:
          rechnungenIt.addFilter("rechnung.datum <= ? ", value);
          break;
        case NAME:
          joinMitglied = true;
          rechnungenIt.addFilter(
              "((lower(mitglied.name) like ?) OR (lower(mitglied.vorname) like ?))",
              "%" + ((String) value).toLowerCase() + "%",
              "%" + ((String) value).toLowerCase() + "%");
          break;
        case MAIL:
          switch ((MailAuswahl) value)
          {
            case OHNE:
              joinMitglied = true;
              rechnungenIt.addFilter(
                  "(mitglied.email is null or length(mitglied.email) = 0)");
              break;
            case MIT:
              joinMitglied = true;
              rechnungenIt.addFilter(
                  "(mitglied.email is  not null and length(mitglied.email) > 0)");
              break;
          }
          break;
        case OHNE_ABBUCHER:
          if ((boolean) value)
          {
            rechnungenIt.addFilter("rechnung.zahlungsweg <> ?",
                Zahlungsweg.BASISLASTSCHRIFT);
          }
          break;
        case DIFFERENZ:
          BigDecimal limit = (BigDecimal) filter.get(Filter.DIFFERENZ_LIMIT);
          if (limit == null)
          {
            limit = BigDecimal.ZERO;
          }
          limit = limit.abs();

          ExtendedDBIterator<PseudoDBObject> differenzIt =
              new ExtendedDBIterator<>(Sollbuchung.TABLE_NAME);
          differenzIt.addColumn(Sollbuchung.T_RECHNUNG + " as rid");
          differenzIt.addColumn("sum(COALESCE(buchung.ist,0) - COALESCE("
              + Sollbuchung.T_BETRAG + ",0)) as dif");
          differenzIt.leftJoin(
              "(SELECT sum(betrag) AS ist, " + Buchung.T_SOLLBUCHUNG
                  + " FROM buchung GROUP BY " + Buchung.T_SOLLBUCHUNG
                  + ") AS buchung",
              Buchung.T_SOLLBUCHUNG + " = " + Sollbuchung.TABLE_NAME_ID);
          differenzIt.addFilter(Sollbuchung.T_RECHNUNG + " IS NOT NULL");

          if (value == Differenz.FEHLBETRAG)
          {
            differenzIt.addHaving("dif < ?", limit.negate());
          }
          else if (value == Differenz.UEBERZAHLUNG)
          {
            differenzIt.addHaving("dif > ?", limit);
          }
          differenzIt.addGroupBy(Sollbuchung.T_RECHNUNG);

          List<String> rechnungsIds = new ArrayList<>();
          while (differenzIt.hasNext())
          {
            Object id = differenzIt.next().getAttribute("rid");
            if (id != null)
            {
              rechnungsIds.add(id.toString());
            }
          }
          if (rechnungsIds.isEmpty())
          {
            return new ArrayList<>();
          }
          rechnungenIt.addFilter(
              "rechnung.id in (" + String.join(",", rechnungsIds) + ")");
          break;
        case DIFFERENZ_LIMIT:
          break;
        default:
          throw new ApplicationException(
              "Filter nicht implementiert: " + entry.getKey().getAnzeigeText());
      }
    }

    if (joinMitglied)
    {
      rechnungenIt.join("mitglied");
      rechnungenIt.addFilter("mitglied.id = rechnung.mitglied");
    }

    return PseudoIterator.asList(rechnungenIt);
  }
}
