package com.inimu.entity;

import java.time.*;

/** DBのWorkshopに対応する内部データ。APIにはDTOを使用する。 */
public class Workshop {
    private Long id;
    private String name;
    private Integer price;
    private Integer durationMinutes;
    private Integer fragranceChoices;
    private Integer selectedFragrances;
    private String takeHome;
    private String location;
    private Boolean active;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public Integer getPrice() { return price; }
    public void setPrice(Integer price) { this.price = price; }
    public Integer getDurationMinutes() { return durationMinutes; }
    public void setDurationMinutes(Integer durationMinutes) { this.durationMinutes = durationMinutes; }
    public Integer getFragranceChoices() { return fragranceChoices; }
    public void setFragranceChoices(Integer fragranceChoices) { this.fragranceChoices = fragranceChoices; }
    public Integer getSelectedFragrances() { return selectedFragrances; }
    public void setSelectedFragrances(Integer selectedFragrances) { this.selectedFragrances = selectedFragrances; }
    public String getTakeHome() { return takeHome; }
    public void setTakeHome(String takeHome) { this.takeHome = takeHome; }
    public String getLocation() { return location; }
    public void setLocation(String location) { this.location = location; }
    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
