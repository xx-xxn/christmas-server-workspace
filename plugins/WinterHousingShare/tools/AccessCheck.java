package kr.xmas.housingshare;
import com.sk89q.worldedit.math.BlockVector3;
import com.sk89q.worldguard.protection.regions.ProtectedCuboidRegion;
import com.sk89q.worldguard.protection.managers.storage.StorageException;
import java.util.*;
public class AccessCheck {
 public static void main(String[] args)throws Exception{
  var owner=UUID.randomUUID();var guest=UUID.randomUUID();var outsider=UUID.randomUUID();var old=UUID.randomUUID();
  var r=new ProtectedCuboidRegion("winterhousing_0_0",BlockVector3.at(0,-64,0),BlockVector3.at(15,319,15));r.getOwners().addPlayer(owner);r.getMembers().addPlayer(old);r.getMembers().addGroup("builders");
  check(MemberAccess.change(r,owner,guest,"Builder",true,()->{}),"invite");check(r.getMembers().contains(guest),"UUID grant");
  reject(()->MemberAccess.change(r,guest,outsider,"Other",true,()->{}));reject(()->MemberAccess.change(r,owner,owner,"Owner",false,()->{}));
  check(!MemberAccess.change(r,owner,guest,"Builder",true,()->{}),"duplicate");check(MemberAccess.change(r,owner,guest,"Builder",false,()->{}),"remove");
  try{MemberAccess.change(r,owner,guest,"Builder",true,()->{throw new StorageException("expected test failure");});throw new AssertionError();}catch(StorageException expected){}
  check(!r.getMembers().contains(guest)&&r.getMembers().contains(old)&&r.getMembers().getGroups().contains("builders")&&r.getOwners().contains(owner),"rollback and preservation");
  r.getMembers().addPlayer("Legacy");check(MemberAccess.change(r,owner,guest,"Legacy",false,()->{}),"legacy name removal");
  System.out.println("MEMBER_ACCESS_OK owner-only changes, duplicates, self-owner protection, UUID access, legacy removal, save rollback and existing data preservation");
 }
 interface Checked{void run()throws Exception;}
 static void reject(Checked f)throws Exception{try{f.run();throw new AssertionError();}catch(IllegalArgumentException expected){}}
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
}
