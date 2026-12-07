package de.jost_net.JVerein.Queries;

import java.util.Map;
import de.jost_net.JVerein.keys.Filter;

public class RechnungQuery
{
  protected Map<Filter, Object> filter = null;

  public RechnungQuery(Map<Filter, Object> filter)
  {
    this.filter = filter;
  }

}
