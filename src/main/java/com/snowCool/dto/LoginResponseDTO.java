package com.snowCool.dto;

public class LoginResponseDTO {
	
	private Long id ;
    private String token;
    private String role;
    private Boolean canCreateCustomer;
    private Boolean canManageGoodsItem;
    private Boolean canManageChallan;
    private Boolean canManageProfile;
    private Boolean canManageSetting;
    private Boolean canManagePassbook;
    private Boolean canManageCustomer;
    
	// Getters and setters
    public String getToken() { return token; }
    public void setToken(String token) { this.token = token; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Long getId() {return id;}
  	public void setId(Long id) {this.id = id;}
	public Boolean getCanCreateCustomer() {return canCreateCustomer;}
	public void setCanCreateCustomer(Boolean canCreateCustomer) {this.canCreateCustomer = canCreateCustomer;}
	public Boolean getCanManageGoodsItem() {return canManageGoodsItem;}
	public void setCanManageGoodsItem(Boolean canManageGoodsItem) {this.canManageGoodsItem = canManageGoodsItem;}
	public Boolean getCanManageChallan() {return canManageChallan;}
	public void setCanManageChallan(Boolean canManageChallan) {this.canManageChallan = canManageChallan;}
	public Boolean getCanManageProfile() {return canManageProfile;}
	public void setCanManageProfile(Boolean canManageProfile) {this.canManageProfile = canManageProfile;}
	public Boolean getCanManageSetting() {return canManageSetting;}
	public void setCanManageSetting(Boolean canManageSetting) {this.canManageSetting = canManageSetting;}
	public Boolean getCanManagePassbook() {return canManagePassbook;}
	public void setCanManagePassbook(Boolean canManagePassbook) {this.canManagePassbook = canManagePassbook;}
	public Boolean getCanManageCustomer() {return canManageCustomer;}
	public void setCanManageCustomer(Boolean canManageCustomer) {this.canManageCustomer = canManageCustomer;}
}

