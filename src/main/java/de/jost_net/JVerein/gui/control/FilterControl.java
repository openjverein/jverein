package de.jost_net.JVerein.gui.control;

import java.math.BigDecimal;
import java.rmi.RemoteException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

import org.eclipse.swt.SWT;
import org.eclipse.swt.widgets.Event;
import org.eclipse.swt.widgets.Listener;
import de.jost_net.JVerein.Einstellungen;
import de.jost_net.JVerein.Einstellungen.Property;
import de.jost_net.JVerein.gui.dialogs.EigenschaftenAuswahlDialog;
import de.jost_net.JVerein.gui.dialogs.EigenschaftenAuswahlParameter;
import de.jost_net.JVerein.gui.dialogs.FilterProfilAuswahlDialog;
import de.jost_net.JVerein.gui.dialogs.ZusatzfelderAuswahlDialog;
import de.jost_net.JVerein.gui.input.BigDecimalInput;
import de.jost_net.JVerein.gui.input.BuchungsartInput;
import de.jost_net.JVerein.gui.input.IntegerNullInput;
import de.jost_net.JVerein.gui.input.KontoauswahlInput;
import de.jost_net.JVerein.gui.input.MitgliedInput;
import de.jost_net.JVerein.gui.input.BuchungsartInput.buchungsarttyp;
import de.jost_net.JVerein.gui.parts.IJVereinPart;
import de.jost_net.JVerein.gui.parts.JVereinTablePart;
import de.jost_net.JVerein.gui.parts.ToolTipButton;
import de.jost_net.JVerein.keys.AbstractInputAuswahl;
import de.jost_net.JVerein.keys.Differenz;
import de.jost_net.JVerein.keys.Filter;
import de.jost_net.JVerein.keys.Filter.FilterArt;
import de.jost_net.JVerein.rmi.Buchungsart;
import de.jost_net.JVerein.rmi.JVereinDBObject;
import de.jost_net.JVerein.rmi.Konto;
import de.jost_net.JVerein.rmi.Mitglied;
import de.jost_net.JVerein.rmi.Projekt;
import de.jost_net.JVerein.rmi.Steuer;
import de.jost_net.JVerein.keys.KeyEnum;
import de.jost_net.JVerein.keys.Kontenfilter;
import de.jost_net.JVerein.util.Datum;
import de.jost_net.JVerein.util.JVDateFormatTTMMJJJJ;
import de.willuhn.datasource.BeanUtil;
import de.willuhn.datasource.GenericObject;
import de.willuhn.datasource.pseudo.PseudoIterator;
import de.willuhn.datasource.rmi.DBIterator;
import de.willuhn.datasource.rmi.DBObject;
import de.willuhn.datasource.rmi.ObjectNotFoundException;
import de.willuhn.jameica.gui.AbstractView;
import de.willuhn.jameica.gui.Action;
import de.willuhn.jameica.gui.input.CheckboxInput;
import de.willuhn.jameica.gui.input.DateInput;
import de.willuhn.jameica.gui.input.DialogInput;
import de.willuhn.jameica.gui.input.SelectInput;
import de.willuhn.jameica.gui.input.Input;
import de.willuhn.jameica.gui.input.TextInput;
import de.willuhn.jameica.gui.parts.Button;
import de.willuhn.jameica.system.OperationCanceledException;
import de.willuhn.jameica.system.Settings;
import de.willuhn.logging.Logger;
import de.willuhn.util.ApplicationException;

public abstract class FilterControl extends AbstractListeControl
{
  private Calendar calendar = Calendar.getInstance();

  public final static String ALLE = "Alle";

  public final static String KEIN_FELD = "Kein Feld ausgewählt";

  public final static String OHNE_STEUER = "Ohne Steuer";

  public final static String OHNE_PROJEKT = "Ohne Projekt";

  final static String ZUSATZFELD_PREFIX = "filter_zusatzfeld.";

  final static String ZUSATZFELDER_PREFIX = "filter_zusatzfelder.";

  // String für allgemeine Settings z.B. settings1
  protected String settingsprefix = "";

  // String für Zusatzfelder
  private String zusatzfeldprefix = ZUSATZFELD_PREFIX;

  // String für Zusatfelder Anzahl
  private String zusatzfelderprefix = ZUSATZFELDER_PREFIX;

  // Sagt, ob DATUM_VON und DATUM_BIS mit den Daten des Geschäftsjahres beim
  // Reset gefüllt werden sollen
  private boolean initVonBis = false;

  protected Settings settings = null;

  protected Kontenfilter kontenfilter = Kontenfilter.ALLE;

  private final Class<? extends JVereinDBObject> objectClass;

  /**
   * Map mit allen angewendeten Filtern und dem zugehörigen Input
   */
  private Map<Filter, Input> filterMap = new HashMap<>();

  public FilterControl(AbstractView view)
  {
    this(view, null);
  }

  protected FilterControl(AbstractView view,
      Class<? extends JVereinDBObject> objectClass)
  {
    super(view);
    this.objectClass = objectClass;
    settings = new Settings(this.getClass());
    settings.setStoreWhenRead(true);
  }

  public boolean isFilterMapEmpty()
  {
    return filterMap.isEmpty();
  }

  /**
   * Gibt alle angewendeten Filter zurück
   * 
   * @return
   */
  public Map<Filter, Object> getFilter()
  {
    Map<Filter, Object> filter = new HashMap<>();
    for (Entry<Filter, Input> entry : filterMap.entrySet())
    {
      Object value = entry.getValue().getValue();
      if (value == null
          || (value instanceof String && ((String) value).isBlank()))
      {
        continue;
      }
      filter.put(entry.getKey(), value);
    }
    return filter;
  }

  /**
   * Gibt den gewünschten Filter Value zurück
   * 
   * @param f
   *          Filter
   * 
   * @return
   */
  public Object getFilterValue(Filter f)
  {
    if (f != null && filterMap.get(f) != null)
    {
      return filterMap.get(f).getValue();
    }
    return null;
  }

  /**
   * Prüft ob alle Input Felder ausgefüllt sind
   * 
   * @return
   */
  public boolean checkFilter()
  {
    for (Entry<Filter, Input> entry : filterMap.entrySet())
    {
      Object value = entry.getValue().getValue();
      if (value == null
          || (value instanceof String && ((String) value).isBlank()))
      {
        return false;
      }
    }
    return true;
  }

  /**
   * Gibt alle Angewendeten Filter als Map zurück. Value ist der angezeigte
   * Text.
   * 
   * @param alle
   *          wenn true werden auch die nicht eingeblendeten Filter
   *          zurückgegeben
   * @return
   * @throws RemoteException
   */
  public Map<Filter, String> getFilterText(boolean alle) throws RemoteException
  {
    Map<Filter, String> map = new HashMap<>();

    for (Filter filter : Filter.values())
    {
      // Diese Filter gibt es nicht, sie werden aus dem KontoFilter gesetzt
      if (filter == Filter.KONTO_NR || filter == Filter.KONTO_BEZEICHNUNG)
      {
        continue;
      }

      Input input = filterMap.get(filter);
      Object value = input == null ? null : input.getValue();
      String text = "";

      if (value == null
          || (value instanceof String && ((String) value).isBlank()))
      {
        if (filter == Filter.KONTO)
        {
          if (alle)
          {
            map.put(Filter.KONTO_NR, "");
            map.put(Filter.KONTO_BEZEICHNUNG, "");
          }
        }
        if (alle)
        {
          value = "";
        }
        else
        {
          continue;
        }
      }

      if (value instanceof Date)
      {
        text = new SimpleDateFormat("yyyyMMdd").format(value);
      }
      else if (input instanceof SelectInput)
      {
        text = ((SelectInput) input).getText();
      }
      else if (input instanceof CheckboxInput)
      {
        if (alle)
        {
          text = ((Boolean) value) ? "Ja" : "Nein";
        }
        else
        {
          text = ((Boolean) value) ? "Ja" : "";
        }
      }
      else if (input instanceof DialogInput)
      {
        text = ((DialogInput) input).getText();
      }
      else
      {
        text = value.toString();
      }

      if (alle
          || (!text.isBlank() && !text.equals(ALLE) && !text.equals(KEIN_FELD)))
      {
        map.put(filter, text);

        if (filter == Filter.KONTO && value instanceof Konto konto)
        {
          map.put(Filter.KONTO_NR, konto.getNummer());
          map.put(Filter.KONTO_BEZEICHNUNG, konto.getBezeichnung());
        }
      }
    }

    return map;
  }

  /**
   * Erstellt den Filter-Input
   * 
   * @param filter
   * @param array
   *          Liste der Elemente
   * @return
   * @throws RemoteException
   * @throws ApplicationException
   */
  public Input getFilterInput(Filter filter, KeyEnum[] array)
      throws RemoteException, ApplicationException
  {
    filter.setArray(array);
    return getFilterInput(filter);
  }

  /**
   * Erstellt den Filter-Input
   * 
   * @param filter
   * @return
   * @throws RemoteException
   * @throws ApplicationException
   */
  @SuppressWarnings("unchecked")
  public Input getFilterInput(Filter filter)
      throws RemoteException, ApplicationException
  {
    if (filterMap.get(filter) != null)
    {
      throw new ApplicationException(
          "Filter kann nicht doppelt verwendet werden: "
              + filter.getAnzeigeText());
    }
    Input input = null;
    String settingValue = settings
        .getString(settingsprefix + filter.getSetting(), "");
    switch (filter.getArt())
    {
      case TEXT:
        input = new TextInput(settingValue, 50);
        input.setName(filter.getAnzeigeText());
        break;
      case BETRAG:
        input = new TextInput(settingValue, 50)
        {
          @Override
          protected void update()
          {
            super.update();
            this.text.setToolTipText(
                "Nach Betrag Suchen\nFolgende Vergleichsoperatoren sind möglich:\n<\t>\t>=\t<=\t| (Betrag)\t.. (Bereich)");
          }
        };
        input.setName(filter.getAnzeigeText());
        break;
      case CHECKBOX:
        input = new CheckboxInput(Boolean.valueOf(settingValue));
        input.addListener(new FilterListener());
        break;
      case INTEGER:
        input = new IntegerNullInput(
            settingValue != null && !settingValue.isEmpty()
                ? Integer.parseInt(settingValue)
                : null);
        input.setName(filter.getAnzeigeText());
        break;
      case BIGDECIMAL:
        input = new BigDecimalInput(
            (settingValue != null && !settingValue.isEmpty())
                ? new BigDecimal(settingValue)
                : null,
            Einstellungen.BIGDECIMALFORMAT);
        input.setName(filter.getAnzeigeText());

        if (filter.equals(Filter.DIFFERENZ_LIMIT))
        {
          Input dif = filterMap.get(Filter.DIFFERENZ);
          if (dif != null && dif.getValue() == null)
          {
            input.setEnabled(false);
          }
        }
        break;
      case DATE:
        Date d = null;
        if (settingValue != null)
        {
          try
          {
            d = new JVDateFormatTTMMJJJJ().parse(settingValue);
          }
          catch (ParseException ignore)
          {
          }
        }
        input = new DateInput(d, new JVDateFormatTTMMJJJJ());
        input.setName(filter.getAnzeigeText());
        break;
      case EIGENSCHAFTEN:
        EigenschaftenAuswahlParameter param = new EigenschaftenAuswahlParameter(
            settingValue);
        final EigenschaftenAuswahlDialog d1 = new EigenschaftenAuswahlDialog(
            param);
        DialogInput dialogInput = new DialogInput(param.getString(), d1)
        {
          @Override
          protected void update() throws OperationCanceledException
          {
            this.getControl().setToolTipText(this.getText());
            super.update();
          }

          @Override
          public void setValue(Object value)
          {
            super.setValue(value);
            d1.setValue((EigenschaftenAuswahlParameter) value);
          }
        };

        d1.addCloseListener(e -> {
          if (e.detail != SWT.CANCEL)
          {
            EigenschaftenAuswahlParameter p = (EigenschaftenAuswahlParameter) e.data;
            dialogInput.setText(p == null ? "" : p.getString());
            dialogInput.setValue(p);
            refresh();
          }
        });
        dialogInput.disableClientControl();

        dialogInput.setName(filter.getAnzeigeText());
        dialogInput.setValue(param);
        input = dialogInput;
        break;
      case ZUSATZFELD:
        ZusatzfelderAuswahlDialog dialog = new ZusatzfelderAuswahlDialog(
            settings, zusatzfeldprefix, zusatzfelderprefix);

        DialogInput dInput = new DialogInput("", dialog)
        {
          @Override
          protected void update() throws OperationCanceledException
          {
            this.getControl().setToolTipText(this.getText());
            String text = "";
            int counter = settings.getInt(zusatzfelderprefix + "counter", 0);
            for (int i = 1; i <= counter; i++)
            {
              String t = settings.getString(zusatzfeldprefix + i + ".value",
                  "");
              if (!t.isBlank() && !t.equals("false"))
              {
                text += settings.getString(zusatzfeldprefix + i + ".name", "")
                    + " " + t + "\n";
              }
            }
            this.setValue(text);
            super.update();
          }

          @Override
          public void setValue(Object value)
          {
            super.setValue(value);
            if (value == null)
            {
              dialog.reset();
            }
          }
        };
        dialog.addCloseListener(c -> {
          setZusatzfelderAuswahl(dInput);
          refresh();
        });
        setZusatzfelderAuswahl(dInput);
        dInput.setName("Zusatzfelder");
        dInput.disableClientControl();
        input = dInput;
        break;
      case SELECT:
      case SELECT_OHNE_NULL:
        boolean alle = true;
        if (filter.getArt() == FilterArt.SELECT_OHNE_NULL)
        {
          alle = false;
        }
        // EnumKey Select
        if (filter.getArray() != null)
        {
          KeyEnum[] array = filter.getArray();
          KeyEnum def = null;
          if (settingValue != null && !settingValue.isBlank())
          {
            try
            {
              int defaultInt = Integer.parseInt(settingValue);
              for (KeyEnum a : array)
              {
                if (defaultInt == a.getKey())
                {
                  def = a;
                  break;
                }
              }
            }
            catch (NumberFormatException ignore)
            {
            }
          }
          input = new SelectInput(array, def);
          if (filter.equals(Filter.DIFFERENZ))
          {
            input.addListener(new DifferenzListener());
          }
        }
        // DBObject Select
        else if (filter.getDbObject() != null)
        {

          DBObject def0 = null;
          // Extra DB Einträge die nicht in der DB gespeichert sind
          if (filter.equals(Filter.PROJEKT))
          {
            def0 = (Projekt) Einstellungen.getDBService()
                .createObject(Projekt.class, null);
            ((Projekt) def0).setBezeichnung(OHNE_PROJEKT);
          }
          else if (filter.equals(Filter.STEUER))
          {
            def0 = (Steuer) Einstellungen.getDBService()
                .createObject(Steuer.class, null);
            ((Steuer) def0).setName(OHNE_STEUER);
          }

          DBObject def = null;
          List<DBObject> list = null;
          if (settingValue != null && !settingValue.isBlank())
          {
            if (settingValue.equals("0"))
            {
              def = def0;
            }
            else
            {
              try
              {
                def = Einstellungen.getDBService()
                    .createObject(filter.getDbObject(), settingValue);
              }
              catch (ObjectNotFoundException e)
              {
              }
            }
          }

          if (filter.equals(Filter.ABRECHNUNGSLAUF))
          {
            alle = false;
            DBIterator<?> it = Einstellungen.getDBService()
                .createList(filter.getDbObject());
            it.setOrder("ORDER BY id desc");
            it.setLimit(10);
            list = PseudoIterator.asList(it);
          }
          else
          {
            list = new ArrayList<>(
                Einstellungen.getList(filter.getDbObject(), Map.of()));

            if (list != null)
            {
              list.sort((a, b) -> {
                try
                {
                  return BeanUtil.toString(a).toString()
                      .compareTo(BeanUtil.toString(b));
                }
                catch (RemoteException e)
                {
                  Logger.error("Fehler beim Sortieren der Filter-Liste", e);
                  return 0;
                }
              });
              if (def0 != null)
              {
                list.add(0, def0);
              }
            }
          }
          input = new SelectInput(list, def);
        }
        else
        {
          throw new ApplicationException("Select hat keine Liste Definiert!");
        }
        if (alle)
        {
          ((SelectInput) input).setPleaseChoose(ALLE);
        }
        input.setName(filter.getAnzeigeText());
        input.addListener(new FilterListener());
        break;
      case KONTO:
        input = new KontoauswahlInput().getKontoAuswahl(true, settingValue,
            false, true, kontenfilter);
        input.addListener(new FilterListener());
        input.setName(filter.getAnzeigeText());
        break;
      case MITGLIED:
        Mitglied mg = null;
        if (settingValue != null && !settingValue.isBlank())
        {
          try
          {
            mg = (Mitglied) Einstellungen.getDBService()
                .createObject(Mitglied.class, settingValue);
          }
          catch (ObjectNotFoundException e)
          {
            //
          }
        }
        input = new MitgliedInput().getMitgliedInput(input, mg,
            (Integer) Einstellungen.getEinstellung(Property.MITGLIEDAUSWAHL));
        input.addListener(new FilterListener());
        input.setName(filter.getAnzeigeText());
        if (input instanceof SelectInput)
        {
          ((SelectInput) input).setPleaseChoose(ALLE);
          if (mg == null)
          {
            ((SelectInput) input).setPreselected(null);
          }
        }
        break;
      case BUCHUNGSART:
        input = (SelectInput) new BuchungsartInput().getBuchungsartInput(null,
            buchungsarttyp.BUCHUNGSART, AbstractInputAuswahl.ComboBox);

        List<Buchungsart> suchliste = (List<Buchungsart>) ((SelectInput) input)
            .getList();
        ArrayList<Buchungsart> liste = new ArrayList<>();
        Buchungsart b1 = (Buchungsart) Einstellungen.getDBService()
            .createObject(Buchungsart.class, null);
        b1.setNummer("");
        b1.setBezeichnung("Ohne Buchungsart");
        b1.setArt(-1);
        liste.add(b1);
        for (Buchungsart ba : suchliste)
        {
          liste.add(ba);
        }
        Buchungsart b = null;
        if (settingValue != null && !settingValue.isBlank())
        {
          if (settingValue.equals("0"))
          {
            b = b1;
          }
          else
          {
            try
            {
              b = (Buchungsart) Einstellungen.getDBService()
                  .createObject(Buchungsart.class, settingValue);
            }
            catch (ObjectNotFoundException e)
            {
              //
            }
          }
        }
        ((SelectInput) input).setList(liste);
        input.setValue(b);
        input.addListener(new FilterListener());
        ((SelectInput) input).setPleaseChoose(FilterControl.ALLE);
        input.setName(filter.getAnzeigeText());
        break;
    }
    filterMap.put(filter, input);

    return input;
  }

  public void refresh()
  {
    try
    {
      saveFilterSettings();
      TabRefresh();
    }
    catch (RemoteException | ApplicationException e)
    {
      Logger.error("Fehler", e);
    }
  }

  public Class<? extends JVereinDBObject> getObjectClass()
  {
    return objectClass;
  }

  protected void TabRefresh() throws ApplicationException
  {
    if (objectClass == null)
    {
      return;
    }

    try
    {
      IJVereinPart part = getTablePart();
      if (part == null)
      {
        return;
      }
      if (!(part instanceof JVereinTablePart table))
      {
        throw new ApplicationException(
            "Der Tabellenpart unterstützt keinen Listen-Refresh");
      }

      Iterable<?> items = Einstellungen.getList(objectClass, getFilter());
      table.removeAll();
      for (Object item : items)
      {
        table.addItem(item);
      }
      table.sort();
    }
    catch (RemoteException e)
    {
      throw new ApplicationException("Fehler beim Refresh der Tabelle", e);
    }
  }

  public class FilterListener implements Listener
  {
    @Override
    public void handleEvent(Event event)
    {
      if (event.type != SWT.Selection)
      {
        return;
      }
      refresh();
    }
  }

  public void init(String settingsprefix)
  {
    if (settingsprefix != null)
    {
      this.settingsprefix = settingsprefix;
      this.zusatzfeldprefix = settingsprefix + ZUSATZFELD_PREFIX;
      this.zusatzfelderprefix = settingsprefix + ZUSATZFELDER_PREFIX;
    }
  }

  public Settings getSettings()
  {
    return settings;
  }

  public String getSettingsPrefix()
  {
    return settingsprefix;
  }

  public String getZusatzfeldPrefix()
  {
    return zusatzfeldprefix;
  }

  public String getZusatzfelderPrefix()
  {
    return zusatzfelderprefix;
  }

  private void setZusatzfelderAuswahl(DialogInput input)
  {
    int selected = settings.getInt(zusatzfelderprefix + "selected", 0);
    String string = "";
    if (selected == 0)
    {
      string = KEIN_FELD;
    }
    else if (selected == 1)
    {
      string = "1 Feld ausgewählt";
    }
    else
    {
      string = String.format("%d Felder ausgewählt", selected);
    }
    input.setText(string);
  }

  /**
   * Aktuelle Filter speichern.
   * 
   * @throws RemoteException
   */
  public void saveFilterSettings() throws RemoteException
  {
    for (Entry<Filter, Input> entry : filterMap.entrySet())
    {
      Filter filter = entry.getKey();
      Object value = entry.getValue().getValue();

      if (value == null)
      {
        value = "";
      }
      else if (value instanceof GenericObject)
      {
        value = ((GenericObject) value).getID();
        if (value == null)
        {
          // Das sind Objekte in SelectInputs die nicht in der DB gespeichert
          // sind z.B. Buchungsart "Ohne Buchungsart"
          value = 0;
        }
      }
      else if (value instanceof Date)
      {
        value = new JVDateFormatTTMMJJJJ().format((Date) value);
      }
      else if (value instanceof KeyEnum)
      {
        value = ((KeyEnum) value).getKey();
      }
      else if (value instanceof EigenschaftenAuswahlParameter)
      {
        value = ((EigenschaftenAuswahlParameter) value).getIdString();
      }
      settings.setAttribute(settingsprefix + filter.getSetting(),
          value.toString());
    }
  }

  private class DifferenzListener implements Listener
  {
    @Override
    public void handleEvent(Event event)
    {
      if (event != null && event.type != SWT.Selection
          && event.type != SWT.FocusOut)
      {
        return;
      }
      Differenz diff = (Differenz) getFilter().get(Filter.DIFFERENZ);
      Input bigDecimalInput = filterMap.get(Filter.DIFFERENZ_LIMIT);
      if (bigDecimalInput != null)
      {
        bigDecimalInput.setEnabled(diff != null);
        if (diff == null)
        {
          bigDecimalInput.setValue(null);
        }
      }
      refresh();
    }
  }

  private enum RANGE
  {
    MONAT,
    TAG
  }

  public ToolTipButton getZurueckButton(Input vonDatum, Input bisDatum)
  {
    return new ToolTipButton("", new Action()
    {
      @Override
      public void handleAction(Object context) throws ApplicationException
      {
        Date von = (Date) vonDatum.getValue();
        Date bis = (Date) bisDatum.getValue();
        if (getRangeTyp(von, bis) == RANGE.TAG)
        {
          int delta = (int) ChronoUnit.DAYS.between(von.toInstant(),
              bis.toInstant());
          delta++;
          calendar.setTime(von);
          calendar.add(Calendar.DAY_OF_MONTH, -delta);
          vonDatum.setValue(calendar.getTime());
          calendar.setTime(bis);
          calendar.add(Calendar.DAY_OF_MONTH, -delta);
          bisDatum.setValue(calendar.getTime());
        }
        else
        {
          LocalDate lvon = von.toInstant().atZone(ZoneId.systemDefault())
              .toLocalDate();
          LocalDate lbis = bis.toInstant().atZone(ZoneId.systemDefault())
              .toLocalDate();
          int delta = (int) ChronoUnit.MONTHS.between(lvon, lbis);
          delta++;
          calendar.setTime(von);
          calendar.add(Calendar.MONTH, -delta);
          vonDatum.setValue(calendar.getTime());
          calendar.add(Calendar.MONTH, delta);
          calendar.add(Calendar.DAY_OF_MONTH, -1);
          bisDatum.setValue(calendar.getTime());
        }
        refresh();
      }
    }, null, false, "go-previous.png");
  }

  public ToolTipButton getVorButton(Input vonDatum, Input bisDatum)
  {
    return new ToolTipButton("", new Action()
    {
      @Override
      public void handleAction(Object context) throws ApplicationException
      {
        Date von = (Date) vonDatum.getValue();
        Date bis = (Date) bisDatum.getValue();
        if (getRangeTyp(von, bis) == RANGE.TAG)
        {
          int delta = (int) ChronoUnit.DAYS.between(von.toInstant(),
              bis.toInstant());
          delta++;
          calendar.setTime(von);
          calendar.add(Calendar.DAY_OF_MONTH, delta);
          vonDatum.setValue(calendar.getTime());
          calendar.setTime(bis);
          calendar.add(Calendar.DAY_OF_MONTH, delta);
          bisDatum.setValue(calendar.getTime());
        }
        else
        {
          LocalDate lvon = von.toInstant().atZone(ZoneId.systemDefault())
              .toLocalDate();
          LocalDate lbis = bis.toInstant().atZone(ZoneId.systemDefault())
              .toLocalDate();
          int delta = (int) ChronoUnit.MONTHS.between(lvon, lbis);
          delta++;
          calendar.setTime(von);
          calendar.add(Calendar.MONTH, delta);
          vonDatum.setValue(calendar.getTime());
          calendar.add(Calendar.MONTH, delta);
          calendar.add(Calendar.DAY_OF_MONTH, -1);
          bisDatum.setValue(calendar.getTime());
        }
        refresh();
      }
    }, null, false, "go-next.png");
  }

  private RANGE getRangeTyp(Date von, Date bis) throws ApplicationException
  {
    if (von == null)
    {
      throw new ApplicationException("Bitte Von Datum eingeben!");
    }
    if (bis == null)
    {
      throw new ApplicationException("Bitte Bis Datum eingeben!");
    }
    if (von.after(bis))
    {
      throw new ApplicationException("Von Datum ist nach Bis Datum!");
    }
    calendar.setTime(von);
    if (calendar.get(Calendar.DAY_OF_MONTH) != 1)
      return RANGE.TAG;
    calendar.setTime(bis);
    calendar.add(Calendar.DAY_OF_MONTH, 1);
    if (calendar.get(Calendar.DAY_OF_MONTH) != 1)
      return RANGE.TAG;
    return RANGE.MONAT;
  }

  /**
   * Buttons
   */
  public Button getSuchenButton()
  {
    return new Button("Suchen", c -> refresh(), null, true, "search.png");
  }

  public Button getSpeichernButton()
  {
    Button b = new Button("Filter-Speichern", c -> {
      try
      {
        saveFilterSettings();
      }
      catch (RemoteException e)
      {
        Logger.error("Fehler", e);
      }
    }, null, false, "document-save.png");
    return b;
  }

  public Button getResetButton()
  {
    return new Button("Filter-Reset", c -> {
      settings.setAttribute(settingsprefix + "profilid", (String) null);
      settings.setAttribute(settingsprefix + "profilname", (String) null);
      Date startGJ = null;
      Date endGJ = null;
      if (initVonBis)
      {
        Calendar calendar = Calendar.getInstance();
        Integer year = calendar.get(Calendar.YEAR);
        try
        {
          startGJ = Datum.toDate((String) Einstellungen
              .getEinstellung(Property.BEGINNGESCHAEFTSJAHR) + year);
          if (calendar.getTime().before(startGJ))
          {
            year = year - 1;
            startGJ = Datum.toDate((String) Einstellungen
                .getEinstellung(Property.BEGINNGESCHAEFTSJAHR) + year);
          }
          calendar.setTime(startGJ);
          calendar.add(Calendar.YEAR, 1);
          calendar.add(Calendar.DAY_OF_MONTH, -1);
          endGJ = calendar.getTime();
        }
        catch (RemoteException | ParseException e)
        {
          Logger.error("Error filter reset", e);
        }
      }

      for (Entry<Filter, Input> entry : filterMap.entrySet())
      {
        Input input = entry.getValue();
        Filter filter = entry.getKey();
        if (input instanceof CheckboxInput)
        {
          input.setValue(false);
        }
        else if (input instanceof IntegerNullInput)
        {
          input.setValue(null);
        }
        else if (input instanceof BigDecimalInput)
        {
          input.setValue(null);
        }
        else if (input instanceof TextInput)
        {
          input.setValue("");
        }
        else if (filter.equals(Filter.EIGENSCHAFTEN))
        {
          ((DialogInput) input).setText("");
          input.setValue(null);
        }
        else if (filter.equals(Filter.ZUSATZFELD))
        {
          DialogInput dInput = (DialogInput) input;
          dInput.setValue(null);
          setZusatzfelderAuswahl(dInput);
        }
        else if (initVonBis && filter.equals(Filter.DATUM_VON))
        {
          input.setValue(startGJ);
        }
        else if (initVonBis && filter.equals(Filter.DATUM_BIS))
        {
          input.setValue(endGJ);
        }
        else if (filter.equals(Filter.KONTO))
        {
          // Nicht löschen
        }
        else
        {
          input.setValue(null);
        }
      }
      refresh();
    }, null, false, "edit-undo.png");
  }

  public Button getProfileButton(AbstractView view)
  {
    Button b = new Button("Filter-Profile", context -> {
      try
      {
        refresh();

        new FilterProfilAuswahlDialog(settings, this, view).open();
      }
      catch (OperationCanceledException | ApplicationException e)
      {
        throw e;
      }
      catch (ObjectNotFoundException e)
      {
        throw new ApplicationException("Keine Tabelle vorhanden!");
      }
      catch (Exception e)
      {
        Logger.error("Fehler beim Profil-Auswahl-Dialog", e);
        throw new ApplicationException("Fehler beim Profil-Auswahl-Dialog");
      }
    }, null, false, "user-check.png");
    return b;
  }

  public void setInitVonBis(boolean value)
  {
    initVonBis = value;
  }
}
