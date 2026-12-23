package com.pragma.archetype.infrastructure.adapter.in.gradle;

import java.util.List;

import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.options.Option;

/** Task that chooses the aggregates and operations of a BIAN service domain. */
public abstract class BianSelectionTask extends BaseCleanArchTask {

  private String aggregates = "";
  private String operations = "";

  @Option(option = "aggregates", description = "Aggregates to implement, comma separated (default: the control record)")
  public void setAggregates(String aggregates) {
    this.aggregates = aggregates;
  }

  @Input
  public String getAggregates() {
    return aggregates;
  }

  @Option(option = "operations", description = "Operations to implement, comma separated: Aggregate.Operation (default: all of each aggregate)")
  public void setOperations(String operations) {
    this.operations = operations;
  }

  @Input
  public String getOperations() {
    return operations;
  }

  List<String> chosenAggregates() {
    return CommaSeparated.values(aggregates);
  }

  List<String> chosenOperations() {
    return CommaSeparated.values(operations);
  }
}
