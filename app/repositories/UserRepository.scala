package repositories

import io.getquill.{MysqlJdbcContext, SnakeCase}
import models.User
import play.api.db.Database

import javax.inject.{Inject, Singleton}
import scala.concurrent.{ExecutionContext, Future}

@Singleton
class UserRepository @Inject()(db: Database)(implicit ec: ExecutionContext) {

  lazy val ctx = new MysqlJdbcContext(SnakeCase, db.dataSource.asInstanceOf[javax.sql.DataSource with java.io.Closeable])


  import ctx._ // brings run, quote, querySchema, lift into scope

  private val usersTable = quote(querySchema[User]("users")) // mapping


  def findAll(): Future[Seq[User]] = Future {
    ctx.run(usersTable)
  }

  //create a user
  def create(user: User): Future[User] = Future{
    val generatedId = ctx.run(
      usersTable.insert(
        _.email -> lift(user.email),
        _.password -> lift(user.password),
        _.createdAt -> lift(user.createdAt)
      ).returningGenerated(_.id)
    )

    user.copy(id = generatedId)
  }

  def findByEmail(email:String):Future[Option[User]]=Future{
    ctx.run(usersTable.filter(p=>p.email==lift(email))).headOption
  }



  //find by email(User)

}
