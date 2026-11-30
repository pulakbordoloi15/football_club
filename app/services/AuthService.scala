package services

import org.mindrot.jbcrypt.BCrypt
import pdi.jwt.JwtAlgorithm.HS256
import pdi.jwt.{JwtAlgorithm, JwtClaim, JwtJson}
import play.api.Configuration
import play.api.libs.json.Json

import java.time.Clock
import javax.inject.Inject

class AuthService @Inject()(config:Configuration) {


  private val secret:String=config.get[String]("auth.jwt.secret")

  private val tokenExpiryInSeconds:Long =24 * 60 * 60

  private implicit val clock:Clock= Clock.systemUTC()


  // ═══════════════════════════════════════════════════════════════════════
  //  AuthService — WHEN each method is used
  //
  //   hashPassword(plain)         → at REGISTER
  //                                 (turns user's plain password into
  //                                  a hash to store safely in DB)
  //
  //   verifyPassword(plain, hash) → at LOGIN
  //                                 (does the password user typed match
  //                                  the hash saved in DB?)
  //
  //   generateToken(userId, email) → at LOGIN (and REGISTER)
  //                                  (creates a signed boarding pass
  //                                   for the user)
  //
  //   verifyToken(token)           → at EVERY PROTECTED REQUEST
  //                                  (middleware checks the Authorization
  //                                   header on every API call — proves the
  //                                   user is still who they say they are)
  // ═══════════════════════════════════════════════════════════════════════

  //Password hashing
  def hashPassword(plain:String):String=
    BCrypt.hashpw(plain,BCrypt.gensalt())

  def verifyPassword(plain:String,hash:String):Boolean={
    BCrypt.checkpw(plain,hash)
  }

  //Jwt
  //Generating a signed token containing userId+ email + expiry
  def generateToken(userId:Long,email:String):String={
    val claim=JwtClaim(
      content=Json.obj("userId"->userId,"emailId"->email).toString).issuedNow.expiresIn(tokenExpiryInSeconds)

    JwtJson.encode(claim,secret,HS256)
  }

  //Verify a token..returns Some(userId) if valid , None if expired/forged
  def verifyToken(token:String):Option[Long]={
    JwtJson.decodeJson(token,secret,Seq(JwtAlgorithm.HS256)).toOption
      .flatMap(json=>(json\"userId").asOpt[Long])
  }

}
