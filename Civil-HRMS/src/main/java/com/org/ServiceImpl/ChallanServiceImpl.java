package com.org.ServiceImpl;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.org.Entity.Challans;
import com.org.Entity.User;
import com.org.Repository.ChallansRepository;
import com.org.Repository.UserRepository;
import com.org.Service.ChallanService;

@Service
public class ChallanServiceImpl implements ChallanService {

	private final ChallansRepository challansRepo;

	private final String UPLOAD_DIR = "uploads/challan-photos/";
 
	private final UserRepository userRepo;
	
	ChallanServiceImpl(ChallansRepository challansRepo,UserRepository userRepo) {
		this.challansRepo = challansRepo;
		this.userRepo =userRepo;
	}
	
	
	@Override
	public List<Challans> getAllChallans() {
	    return challansRepo.findAll(org.springframework.data.domain.Sort.by(org.springframework.data.domain.Sort.Direction.DESC, "date"));
	}


	 @Override
	 public void saveChallan(Challans challan, MultipartFile photoFile1, MultipartFile photoFile2, MultipartFile photoFile3, String username) {
	     try {
	         User user = userRepo.findByEmail(username); 
	         if (user == null) {
	             throw new RuntimeException("User not found in database");
	         }
	         challan.setUser(user); 
	         if (photoFile1 != null && !photoFile1.isEmpty()) {
	             String photo1Path = saveFile(photoFile1, "challan");
	             challan.setChallanPhoto(photo1Path); 
	         }
	         if (photoFile2 != null && !photoFile2.isEmpty()) {
	             String photo2Path = saveFile(photoFile2, "material");
	             challan.setMaterialPhoto(photo2Path); 
	         }
	         if (photoFile3 != null && !photoFile3.isEmpty()) {
	             String photo3Path = saveFile(photoFile3, "vehicle");
	             challan.setVehiclePhoto(photo3Path); 
	         }
	         challansRepo.save(challan);

	     } catch (IOException e) {
	         
	         throw new RuntimeException("Error occurred while saving file uploads: " + e.getMessage(), e);
	     }
	 }

	 private String saveFile(MultipartFile file, String prefix) throws IOException {
	     Path uploadPath = Paths.get(UPLOAD_DIR);

	     if (!Files.exists(uploadPath)) {
	         Files.createDirectories(uploadPath);
	     }

	     String originalFilename = file.getOriginalFilename();
	     String uniqueFileName = prefix + "_" + UUID.randomUUID().toString() + "_" + originalFilename;

	     Path filePath = uploadPath.resolve(uniqueFileName);
	     Files.copy(file.getInputStream(), filePath, StandardCopyOption.REPLACE_EXISTING);

	     return filePath.toString();
	 }

	 @Override
	 public void deleteChallanById(Long id) {
	     
	     Challans challan = challansRepo.findById(id)
	             .orElseThrow(() -> new RuntimeException("Challan not found with id: " + id));

	     deletePhysicalFile(challan.getChallanPhoto());
	     deletePhysicalFile(challan.getMaterialPhoto());
	     deletePhysicalFile(challan.getVehiclePhoto());

	     challansRepo.deleteById(id);
	 }
	
	 
	 private void deletePhysicalFile(String filePathString) {
	     if (filePathString != null && !filePathString.isEmpty()) {
	         try {
	             Path filePath = Paths.get(filePathString);
	             Files.deleteIfExists(filePath);
	         } catch (IOException e) {
	             
	             System.err.println("Failed to delete file at: " + filePathString + " Error: " + e.getMessage());
	         }
	     }
	 }


	
}
