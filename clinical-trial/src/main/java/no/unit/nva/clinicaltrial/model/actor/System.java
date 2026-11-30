package no.unit.nva.clinicaltrial.model.actor;

public record System(String process) implements Actor {

  @Override
  public String name() {
    return process;
  }

  @Override
  public ActorType kind() {
    return ActorType.SYSTEM;
  }
}
